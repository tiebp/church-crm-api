# Design

## Context

See `proposal.md` for motivation and the delta specs for observable requirements. Existing `organization.internal.church` and `organization.internal.congregation` capabilities own `Church` and `Congregation` entities and already create one main congregation with each church via `Congregation.createMain(...)`; `organization.congregations` already carries a partial unique index enforcing one main congregation per church (V1 migration). No congregation API or public lookup contract exists, and `membership.internal.families` stores families without any congregation reference. Flyway owns both schemas, and cross-schema foreign keys are prohibited (ADR-0009). Cross-module access must go through the organization public API (ADR-0002), and tenant identity comes only from the JWT `organization_id` claim (ADR-0003, ADR-0004), with cross-church lookups returning 404 (ADR-0005).

## Goals / Non-Goals

**Goals:**
- Add an ADMIN-protected congregation creation endpoint and authenticated list/get endpoints scoped to the JWT church.
- Expose a small synchronous public organization contract that membership uses to resolve and validate congregations without importing `organization.internal`.
- Store a required `congregationId` on families, defaulting omitted creation values to the church's main congregation and backfilling existing rows in membership migration V5.
- Add a scoped PATCH endpoint that updates only family `name` and `congregationId`, enforcing validation, uniqueness, audit, and no-side-effect rules.

**Non-Goals:**
- No congregation update/delete, main-congregation reassignment, or congregation-name uniqueness (the existing schema has no such constraint, and the request does not require one).
- No pagination/filtering/sorting on the congregation list; ADR-0019 paged-search machinery is not needed for this fixed-order list.
- No family address/wedding-date/roster updates in PATCH and no changes to family search beyond returning `congregationId` in summaries.
- No new cross-module event; asynchronous events are not suitable for request-time validation.

## Decisions

### 1. Cross-module lookup through a public `OrganizationFacade` interface
- Place in the organization public root (`organization/`):
  - `OrganizationFacade` with `Optional<CongregationDto> findByIdAndChurchId(UUID id, UUID churchId)` and `Optional<CongregationDto> findMainByChurchId(UUID churchId)`.
  - `PostCongregationDto(String name, AddressDto address)`, `CongregationDto(id, churchId, name, isMain, address, createdBy, createdAt, updatedBy, updatedAt)`, and `CongregationSummaryDto(id, churchId, name, isMain, address)`.
- Reuse the existing organization `AddressDto` for congregational addresses; normalize the name and optional address fields in `PostCongregationDto`'s compact constructor using `StringUtils.normalize`, so blank/whitespace names become null and fail `@NotBlank`/`@Size`, while empty optional address fields become null before Bean Validation.
- `organization.internal.OrganizationFacadeService` implements `OrganizationFacade` as a facade delegating to `CongregationService`; membership injects the public interface only. Membership never imports `Congregation` or any `organization.internal` type, keeping Spring Modulith dependency direction `membership -> organization` (ADR-0002).
- Alternative considered: publishing a `CongregationCreated` event and querying/caching in membership. Rejected because creation and PATCH need synchronous validation/lookup inside the request transaction; events fit post-commit workflows, not read contracts (ADR-0012).

### 2. Congregation module structure, security, and ordering
- Internal package placement per ADR-0022 with separate organization capabilities:
  - `organization.internal.church`: `Church`, `ChurchRepository`, `ChurchMapper`, `IChurchService`/`ChurchService`, `OrganizationController`, and `.errors` (`ChurchNotFoundException`, `ChurchHostnameAlreadyExistsException`).
  - `organization.internal.congregation`: `Congregation`, `Address`, `CongregationRepository`, `CongregationMapper`, `CongregationService`, `CongregationController`, and `.errors` (`CongregationNotFoundException`, `CongregationConflictException`).
  - `organization.internal`: `OrganizationFacadeService` facade implementing the public `OrganizationFacade` contract and delegating to `CongregationService`.
  - No `.validators` or `.resolvers` are needed initially: creation has only Bean Validation constraints and no user-triggered uniqueness rule; the existing organization schema already enforces the main-congregation partial unique index.
- `CongregationController` at `/churches/congregation`:
  - `POST /churches/congregation`, `@PreAuthorize("hasRole('ADMIN')")`, `@Valid @RequestBody PostCongregationDto`, `@OrganizationId UUID organizationId`, returns `201` with `CongregationDto` and `Location: /churches/congregation/{id}` (URI assembled like the existing family controller).
  - `GET /churches/congregation`, authenticated (no pre-authorize role), returns ordered list of `CongregationSummaryDto` (ADR-0018 query-shaped list model omits audit fields).
  - `GET /churches/congregation/{id}`, authenticated (no pre-authorize role), returns `CongregationDto`.
  - All responses are `ResponseEntity` per ArchUnit Rule #8 and documented with bearer JWT security (ADR-0015).
- `CongregationRepository` uses church-scoped query methods: `findByChurchIdAndId`, `findByChurchIdAndIsMainTrue`, and `findByChurchIdOrderByIsMainDescNameAscIdAsc` for the unpaged list. The list order is deterministic with `isMain` descending (main first), `name` ascending, `id` ascending; no pagination.
- Creation flow: load `Church` by organization id via `ChurchRepository.findById` (existing `ChurchNotFoundException`), map `PostCongregationDto` to a new `Congregation` ignoring `id`, `audit`, `church` and `isMain`, set `church` and `isMain = false`, then persist with `ConflictSafeSave.saveAndFlush` using `List<ConstraintViolationResolver<PostCongregationDto>>` and typed `CongregationConflictException` fallback (ADR-0020). The new row is added through the repository, not `Church.congregations`, so the church aggregate and existing main congregation are untouched. `churchId` in responses is mapped from `congregation.church.id`; audit fields flatten through MapStruct like existing `ChurchMapper`.
- `OrganizationFacadeService` delegates to `CongregationService`, which reuses the same scoped repository methods and maps to `CongregationDto`; membership receives only the public DTO and validates tenancy by passing the JWT `churchId` into the lookup. Unknown and cross-church ids both yield `Optional.empty()` -> typed 404 at the caller (ADR-0005).
- Alternative considered: exposing an `isMain` or `churchId` field in `PostCongregationDto`. Rejected because main status is only created with the church and tenant identity comes from the JWT; extra body fields are ignored by Jackson.

### 3. Family persistence, read models, and migration
- Add `UUID congregationId` to `PostFamilyDto`, `FamilyDto`, and `FamilySummaryDto`; add `PatchFamilyDto(String name, UUID congregationId)` and keep write/read DTOs separate (ADR-0018). `Family` gains `@Column(name = "congregation_id", nullable = false) UUID congregationId`. It is a plain UUID reference, not a JPA relationship, because cross-module entities and cross-schema FKs are disallowed (ADR-0009).
- `FamilyMapper` maps `congregationId` into detail and summary read models, ignores it in `toEntity(PostFamilyDto)` and sets the resolved value explicitly in the service. `Family` keeps its UUID PK, embedded `Audit`, no inheritance, and auditing listener (ADR-0010).
- Flyway migration `membership/V5__add_family_congregation.sql` (ADR-0009):
  1. `ALTER TABLE membership.families ADD COLUMN congregation_id UUID;`
  2. Backfill from `organization.congregations` where `c.church_id = f.church_id AND c.is_main = true`.
  3. `ALTER TABLE membership.families ALTER COLUMN congregation_id SET NOT NULL;`
  4. Create index `idx_families_congregation_id ON membership.families(congregation_id);`
  No cross-schema foreign key is added. The one-time backfill reads the organization schema; membership already depends on organization, and every application-created church has a main congregation. The DDL intentionally has no default so every future insert must supply a validated congregation id.

### 4. Family creation and PATCH flow
- `PatchFamilyDto` requires a non-blank `name` of 3-200 characters after trimming; its compact constructor trims a non-null value and `@NotBlank`/`@Size` reject missing, blank, or out-of-range values. `congregationId == null` means "omitted"; congregation cannot be cleared. Bean Validation covers all pure field constraints, so no extra `ValidationRule<WriteDto>` components are required for this change (ADR-0023 remains the mechanism for any future pure service rules).
- `FamilyService.create` keeps the existing duplicate-name pre-check, then resolves the congregation before mapping/persisting:
  - Provided `congregationId`: `organizationFacade.findByIdAndChurchId(dto.congregationId(), churchId)`; empty -> `FamilyCongregationNotFoundException(congregationId)` (404).
  - Omitted `congregationId`: `organizationFacade.findMainByChurchId(churchId)`; empty -> `FamilyMainCongregationNotFoundException(churchId)` (typed 404 for a missing default target); log an error because this indicates broken church data.
  - Map with existing `FamilyMapper`, set `churchId` and resolved `congregationId`, and flush with existing `ConflictSafeSave` + `List<ConstraintViolationResolver<PostFamilyDto>>` resolvers/fallback.
- `FamilyService.update(UUID id, PatchFamilyDto dto, UUID churchId)` (`@Transactional`):
  1. Load `findByChurchIdAndId(churchId, id, FamilyRosterSort.FAMILY_ORDER)` through the `FamilyRepository` EntityGraph -> `FamilyNotFoundException` (404).
  2. Compute `nameChanged`; compute `congregationChanged` only when `congregationId` is supplied and differs from the current congregation. If neither changed, return the current detail without saving so audit fields do not change.
  3. If `nameChanged`, pre-check `existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, name, id)` -> `FamilyNameAlreadyExistsException` (409).
  4. If `congregationChanged`, resolve through `organizationFacade.findByIdAndChurchId` -> 404 on empty; otherwise fall back to the family's current congregation ID.
  5. Set the required validated name and resolved congregation ID, then flush with `ConflictSafeSave` using `PatchFamilyDto` resolvers (`PatchFamilyNameConflictResolver` reuses the unique-name mapping for `FamilyNameAlreadyExistsException`, fallback `FamilyConflictException`; ADR-0020/ADR-0021/ADR-0022).
  6. Return `FamilyDto` through `FamilyMapper.toDto(family, family.getPeople())`; the EntityGraph loads the family and SQL-ordered roster in one query and no person rows are modified.
- Typed exceptions go in `membership.internal.families.errors`: `FamilyCongregationNotFoundException`, `FamilyMainCongregationNotFoundException` (both extend `NotFoundException` with encapsulated resource type/id), reusing `FamilyNameAlreadyExistsException` and `FamilyConflictException`. Services throw only these typed subclasses, never raw base exceptions with inline messages (ADR-0021).
- Bean Validation stays on write DTOs (`@NotBlank`, `@Size`, `@Valid`) and global exception handling remains unchanged (ADR-0013).

### 5. API/error behavior and OpenAPI
- `FamilyController` adds `PATCH /membership/families/{id}` with `@Valid @RequestBody PatchFamilyDto` and `@OrganizationId UUID churchId`, returning `ResponseEntity<FamilyDto>`. Authorized for any authenticated JWT, matching existing family endpoints (no role requirement).
- OpenAPI annotations document the new `/churches/congregation` endpoints and family PATCH, allowed fields, 201/200 success, and 400/401/403/404/409/500 responses as applicable; generated OpenAPI tests assert PATCH is documented and DELETE is absent.
- Cross-tenant family or congregation references return 404 everywhere; distinct resource-existence errors are hidden (ADR-0005). Role failures for non-ADMIN congregation creation return 403 because that is a missing authority, not a tenant lookup (ADR-0006).

## Risks / Trade-offs

- [A church has no main congregation when V5 runs] -> The backfill leaves rows null and `SET NOT NULL` fails. Mitigate by running a pre-deployment check for churches without a main congregation and repairing data before migration; application church creation always seeds a main congregation.
- [Membership migration reads `organization` schema] -> Ties the backfill SQL to organization table/column names, though runtime has no cross-schema FK. This is acceptable under ADR-0009's shared-database schema-per-module model; if schemas move to separate databases later, the migration would need replacement.
- [Family congregation id can become orphaned by direct SQL] -> No cross-schema FK by policy; API paths resolve and validate supplied congregation changes through `OrganizationFacade` while omitted/unchanged values retain the stored ID. Add operational integrity reporting if needed rather than a FK.
- [PATCH name uniqueness race] -> Pre-check is not race-free; the existing unique index remains the enforcement, and flush-time `PatchFamilyNameConflictResolver` maps races to 409 (ADR-0020).
- [Patch DTO cannot clear `congregationId`] -> Intentional: every family must belong to a congregation. Document omission semantics in OpenAPI.
- [Unpaged congregation list can grow] -> Acceptable for current small per-church lists; note in `docs/adr/README.md` known gaps if desired and introduce ADR-0019 paging later if needed.
- [Existing family tests use random church ids without organization rows] -> Update shared fixtures/tests to create churches (with main congregations) or insert matching organization congregations before family operations; cover provided/omitted/cross-church cases and query-count expectations.

## Migration Plan

1. Before deploying, check existing data:
   `SELECT c.id FROM organization.churches c LEFT JOIN organization.congregations g ON g.church_id = c.id AND g.is_main = true WHERE g.id IS NULL;`
   Repair any rows returned before running V5.
2. Deploy the application with migration V5 and new code together; Flyway runs V5 before Hibernate serves requests. No application dual-write is needed: old rows are backfilled in SQL, and all new rows come through services that set `congregation_id`.
3. Verify V5 applied, no `membership.families` row has null `congregation_id`, family reads return `congregationId`, and congregation endpoints respond per spec.
4. Rollback: revert application code and use a compensating migration to drop the index/column if a full schema rollback is required; because V5 backfills data, a blind rollback loses the new association and is only appropriate before family updates are relied upon.
