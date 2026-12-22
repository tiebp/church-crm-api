# Design

## Context

Family roles are currently a closed enum shared by the API and persistence layer:

- `membership.FamilyRole` is a public enum (`husband`, `wife`, `child`, `other`) with fixed `sortOrder` values 0-3 and a lowercase code.
- `Person.familyRole` is persisted through `FamilyRoleAttributeConverter` into `membership.people.family_role VARCHAR(20) NOT NULL`, guarded by `chk_people_family_role`.
- `PersonMapper.ROSTER_ORDER` and `PersonMapper.toDtoList(...)` order family rosters in Java; `FamilyService.getById(...)` loads the family and roster through `FamilyRepository.findWithRosterByChurchIdAndId(...)` in one entity-graph query.
- Person search stores the enum on `PersonSearchFilter`, and `PersonSpecification.byFamilyRole(...)` compares the converted column.
- `FamilyRoleDtoConverter` converts the internal enum to the public `FamilyRoleDto` enum.

`membership_statuses` already implements the project pattern for church-configurable reference data: tenant-scoped rows with code/label/sort order/active, typed DTOs, seeded defaults, lazy seeding before person validation, composite read-only associations, typed exceptions, conflict resolvers, and Flyway schema constraints (ADR-0009, ADR-0012, ADR-0013, ADR-0018, ADR-0020, ADR-0021, ADR-0022). Family roles should follow that shape while preserving existing person role codes and default labels. See the proposal for the full change scope and the three spec deltas for the required API behavior.

## Goals / Non-Goals

### Goals

- Replace the hardcoded family-role enum and check constraint with church-scoped, persisted role configuration mirroring `membership_statuses`.
- Seed default roles for every church (event-driven for new churches, lazy before person resolution, V4 backfill for existing churches with people) so default person writes keep working.
- Resolve role codes and labels for person detail/list responses and validate active roles on person creation.
- Order family rosters in SQL using the configured role's `sortOrder`, then last name, first name, and id, while keeping family detail at a constant (two) statement count.
- Preserve tenant isolation (ADR-0005), admin-only role creation (ADR-0006), audit fields, and existing person role codes.

### Non-Goals

- No `PATCH`, delete, rename, reorder, or activation endpoints for family roles; role codes are immutable and editing is deferred.
- No public sort parameter or pagination for the roles listing; ordering is fixed by `sortOrder`.
- No custom labels per person, no cross-church role sharing, no membership-status changes.
- No new domain event; only consume the existing `ChurchCreated` event (ADR-0012).
- No change to the single family-detail HTTP request contract; the statement count moves from one to two.

## Decisions

### 1. Capability and package layout (ADR-0002, ADR-0022)

Public API in `org.churchcrm.churchcrmapi.membership`:

- `FamilyRoleDto` becomes an immutable read record (`id`, `churchId`, `code`, `label`, `sortOrder`, `active`, `createdBy`, `createdAt`, `updatedBy`, `updatedAt`), replacing the existing enum with the same simple name.
- `CreateFamilyRoleDto` is an immutable write record (`code`, `label`, `sortOrder`) with Bean Validation constraints mirroring `CreateMembershipStatusDto`: `@NotBlank`, `@Size(max = 50)`, `@Pattern("^[a-z][a-z0-9_]*$")` for `code`; `@NotBlank`, `@Size(max = 100)` for `label`; `@PositiveOrZero` for nullable `sortOrder` defaulting to 0. No `id`, `churchId`, `active`, or audit fields.
- Person DTOs stay public records: `PersonDto.familyRole` and `PersonListItemDto.familyRole` become `String` code values, both add `familyRoleLabel`; `PersonListItemDto.familyRole` is the stored code and `familyRoleLabel` the resolved label. `PostPersonDto.familyRole` becomes `String` with `@NotBlank` (replacing enum validation), and `PersonSearchFilter.familyRole` becomes `String`.

Internal types:

- `membership.internal.roles`: `FamilyRole` entity, `FamilyRoleRepository`, `FamilyRoleMapper`, `FamilyRoleService`, `FamilyRoleController`, `FamilyRoleSeeder`.
- `membership.internal.roles.errors`: `FamilyRoleNotFoundException`, `FamilyRoleCodeAlreadyExistsException`, `FamilyRoleConflictException`.
- `membership.internal.roles.resolvers`: `FamilyRoleCodeConflictResolver`.
- `membership.internal.people`: keep owning code field `Person.familyRole` (`String`) and add a read-only composite association `familyRoleConfig` to `FamilyRole`; add `InvalidFamilyRoleException` under `.errors` (mirroring `InvalidMembershipStatusException`).
- `membership.internal.families.resolvers`: `FamilyRosterSort` holding the fixed Spring Data `Sort` for roster ordering; no public `SortResolver`/free-form sort path because the roster is not a paged endpoint.

Remove `membership.internal.people.FamilyRole`, `FamilyRoleAttributeConverter`, `membership.internal.families.FamilyRoleDtoConverter`, and `PersonMapper.ROSTER_ORDER` / in-memory roster sorting. `FamilyRoleDto` reuse is a breaking source/API change documented in the proposal.

### 2. Schema and migration (ADR-0009, ADR-0010)

`membership/V4__create_family_roles_table.sql` creates `membership.family_roles`:

- `id UUID PRIMARY KEY`, `church_id UUID NOT NULL`, `code VARCHAR(50) NOT NULL`, `label VARCHAR(100) NOT NULL`, `sort_order INTEGER NOT NULL DEFAULT 0`, `active BOOLEAN NOT NULL DEFAULT TRUE`, and audit columns matching existing tables (`created_by`, `created_at`, `updated_by`, `updated_at`).
- Unique index on `(church_id, lower(code))` for case-insensitive per-church code uniqueness.
- Unique index/constraint on `(church_id, code)` as the composite target for `people(church_id, family_role)`.
- Index on `(church_id, sort_order)` for the fixed list query.
- No cross-schema foreign key and no `schema` creation; the schema exists from earlier migrations.

Then the migration:

1. Inserts the four default rows (`husband`/`Husband`/0, `wife`/`Wife`/1, `child`/`Child`/2, `other`/`Other`/3, `active = true`, system audit) for each distinct `church_id` present in `membership.people`, using `ON CONFLICT DO NOTHING` so reruns are harmless. Backfilling from `people` stays inside the `membership` schema and covers every church with existing member data; churches without people are covered by lazy seeding on first person creation.
2. Alters `membership.people.family_role` to `VARCHAR(50)` while preserving values.
3. Drops `chk_people_family_role`.
4. Adds foreign key `fk_people_family_role (church_id, family_role) -> family_roles(church_id, code)`.

The migration runs in one Flyway migration; existing role codes satisfy the FK because all four defaults exist before the constraint is added. `People.family_role` remains the stored code rather than a UUID FK: it preserves wire codes, supports composite tenant-safe FK enforcement, and keeps the existing read/write shape.

Alternative rejected: add a `family_role_id` UUID column instead of keeping code. It would require rewriting existing rows and API payloads and diverge from `membership_statuses`, which keys composite references by `(church_id, code)`.

### 3. Role management capability

`FamilyRole` mirrors `MembershipStatus`: UUID id, `@Embedded Audit audit`, `@EntityListeners(AuditingEntityListener.class)`, no inheritance, church id, code, label, sort order, active flag. All queries and mutations are scoped by `churchId` from `@OrganizationId UUID` (ADR-0004, ADR-0005).

- `FamilyRoleRepository` exposes `findByChurchIdAndId`, `existsByChurchIdAndCodeIgnoreCase`, `findByChurchIdOrderBySortOrderAsc`, and a native idempotent `seedDefaults(UUID churchId)` matching `MembershipStatusRepository.seedDefaults(...)` (four `INSERT ... ON CONFLICT DO NOTHING` rows with `system` audit values).
- `FamilyRoleService.create(...)`: Bean Validation runs on `CreateFamilyRoleDto`; mirror the status pre-check with `existsByChurchIdAndCodeIgnoreCase` -> `FamilyRoleCodeAlreadyExistsException`; default `active = true`, `sortOrder = 0` when null; persist with `ConflictSafeSave.saveAndFlush(...)` and `FamilyRoleCodeConflictResolver` resolving the case-insensitive per-church unique index to a conflict exception, with `FamilyRoleConflictException` fallback (ADR-0020). Audit is populated by JPA.
- `FamilyRoleService.getById(...)` and list use church-scoped repository methods; unknown or cross-church ids throw `FamilyRoleNotFoundException` -> 404 (never 403). The list is fixed order by `sortOrder` ascending and includes inactive roles.
- `FamilyRoleController` at `/membership/family-roles`: `POST` with `@PreAuthorize("hasRole('ADMIN')")` returns 201 and `Location` `/membership/family-roles/{id}`; `GET` list and `GET /{id}` require only authentication. All methods return `ResponseEntity<T>`, use OpenAPI annotations, and take `@OrganizationId UUID` (ArchUnit rules 7-8).
- `FamilyRoleMapper` (MapStruct, spring component model) maps entity to read DTO; create mapping ignores `id`/`audit`, maps request fields and defaults.

Alternatives rejected: reusing the enum plus an extras table splits validation and display ordering; client-defined arbitrary labels on people does not provide church-level ordering or a shared role catalog.

### 4. Seeding lifecycle

- `FamilyRoleSeeder` listens to `organization.ChurchCreated` with `@ApplicationModuleListener` (ADR-0012), calls `seedDefaults(churchId)`, and mirrors `MembershipStatusSeeder` (including logging and failure propagation for Modulith retries). It is idempotent through `ON CONFLICT DO NOTHING`.
- `PersonService.create(...)` runs validation rules first, then seeds statuses and family roles before loading the family/role/status because native seed queries clear the persistence context. Seeding both defaults ensures a newly created church or a lazily touched existing church can resolve default role codes. Lazy seeding reuses existing rows and never creates duplicates.
- `GET` role endpoints do not seed; existing churches without people remain empty until a person is created or a role is explicitly posted. This matches the status capability and avoids cross-schema backfill concerns.

Alternative rejected: synchronous seeding in a `ChurchCreated` listener would change existing event delivery guarantees; lazy-only seeding would leave GET roles empty and miss event-driven consistency. The existing status approach (event + lazy) is reused.

### 5. Person persistence and DTO mapping

- Keep `Person.familyRole` as the writable `String` code column (`@Column(name = "family_role", nullable = false, length = 50)`), matching how `PersonMembershipInfo.statusCode` owns the status code. Add a read-only `@ManyToOne(fetch = FetchType.LAZY)` association `familyRoleConfig` using `@JoinColumns` from `(church_id, family_role)` to `(family_roles.church_id, family_roles.code)` with `insertable = false, updatable = false`, mirroring `Person.membershipStatus`.
- `PersonMapper` maps `familyRole` from the owning code field and `familyRoleLabel` from `familyRoleConfig.label` on both detail and list mappings. On create, `familyRole` maps from `PostPersonDto.familyRole`; the service resolves the `FamilyRole` and sets `familyRoleConfig` for the in-memory response, while the code column is persisted from the DTO value.
- `PersonService.create(...)`: after seeding, resolve `familyRoleRepository.findByChurchIdAndCodeAndActiveTrue(churchId, dto.familyRole())`; any unknown or inactive code throws `InvalidFamilyRoleException` (extends `ValidationException`, field `familyRole`, 400) before persistence. The family role lookup stays a service lookup after pure rules, consistent with status resolution (ADR-0023).
- Remove enum conversion classes. `PersonSpecification.byFamilyRole` compares the `String` code column (`family_role`); an unknown filter code yields an empty page, matching `statusCode`, with no 400.
- Detail entity graph (`findByChurchIdAndId`), list paged `findAll` entity graph, and roster query add `familyRoleConfig` so labels and sort order resolve without N+1 queries. Inactive roles are still loaded and labeled for existing people; only creation requires active roles.

### 6. Family roster ordering

- `FamilyService.getById(...)` loads the family (`FamilyRepository.findByChurchIdAndId`) and then the ordered roster (`PersonRepository.findByChurchIdAndFamilyId(churchId, familyId, FamilyRosterSort.ORDER)` with an entity graph including `family`, `membershipStatus`, and `familyRoleConfig`). `FamilyMapper` maps the family plus the ordered `List<Person>` to `FamilyDto`; no Java sorting remains.
- `FamilyRosterSort.ORDER` is fixed in `membership.internal.families.resolvers`: ascending `familyRoleConfig.sortOrder`, `name.lastName`, `name.firstName`, `id`. These are whitelisted property paths internal to the query, not user input; if a future HTTP sort is added it must go through a `.resolvers` `SortResolver` and `PageableSortResolver` per ADR-0019.
- Remove `FamilyRepository.findWithRosterByChurchIdAndId`, `PersonMapper.ROSTER_ORDER`, `PersonMapper.toDtoList` sorting, and related test fixtures. Query count for family detail is two statements; `FamilyGetQueryCountTest` is updated accordingly. Both statements are church-scoped.
- Roster SQL must handle custom `sortOrder` values and inactive roles/statuses while preserving last-name/first-name/id tie-breakers.

Alternatives rejected: keeping the Java comparator cannot sort by database-configured roles; a single join-fetch query does not guarantee collection order from an entity-graph fetch and makes the fixed SQL ordering implicit; `@OrderBy` on the collection is static and cannot use the Spring Data `Sort` path.

### 7. Error and validation behavior

- Typed exceptions in the capability `.errors` packages (ADR-0021): `FamilyRoleNotFoundException` extends `NotFoundException`; `FamilyRoleCodeAlreadyExistsException` and `FamilyRoleConflictException` extend `ConflictException`; `InvalidFamilyRoleException` extends `ValidationException` with field `familyRole` and a fixed message.
- `ConflictSafeSave.saveAndFlush` plus `FamilyRoleCodeConflictResolver` maps `DataIntegrityViolationException` from the case-insensitive uniqueness index to the typed duplicate conflict; no SQL message parsing in services (ADR-0020).
- Bean Validation remains the request-shape layer for `CreateFamilyRoleDto` and `PostPersonDto`; no cross-field rules are needed, so no `ValidationRule` components are added for role creation.
- Role list/get remain authenticated and church-scoped; cross-church access returns 404. Role creation requires ADMIN.

### 8. API and compatibility impact

- Breaking changes: `FamilyRoleDto` switches from enum to read record; `PersonDto.familyRole` and `PersonListItemDto.familyRole` become strings; `PostPersonDto.familyRole` becomes a string code validated by the service; `GET /membership/people?familyRole=...` no longer returns 400 for unknown values (returns an empty page). Default codes remain lowercase and unchanged, and `familyRoleLabel` is additive.
- Additive API: `/membership/family-roles` create/list/get endpoints and `familyRoleLabel` on person detail/list read models. OpenAPI annotations and descriptions document string codes, label resolution, and filter semantics.
- `PersonDto`/list mapping and `FamilyDto` roster responses include the configured role labels, including inactive roles. New `FamilyRole` rows use system audit on seeding and the authenticated actor on POST.
- No `PATCH`/delete endpoints now; codes remain immutable by convention and are not editable, while `label`, `sort_order`, and `active` are already in the schema for a future update endpoint.

## Risks / Trade-offs

- [Hibernate nested association sort path] The roster sort uses `familyRoleConfig.sortOrder` on a composite read-only association. Hibernate/Spring Data may generate a different join shape than expected when combining `@EntityGraph` and a `Sort` path. Mitigation: verify generated SQL, ordering, and constant two-statement count with integration tests; if the derived query cannot resolve the nested path reliably, use an explicit repository query with a join while still applying the fixed `Sort` paths and keeping the same contract.
- [Two queries instead of one for family detail] Accepted to pair a deterministic SQL-ordered roster with the family lookup; both remain church-scoped and the count is asserted constant. A join-fetch alternative was rejected because collection ordering is not guaranteed.
- [Duplicate `sortOrder` values] No unique constraint on `(church_id, sort_order)`; roles with equal order interleave by last name/first name/id, which is deterministic but may surprise administrators. Future update/reorder endpoints can manage ordering; the current create endpoint accepts non-negative values.
- [Existing churches without people] V4 backfills only churches present in `membership.people`; other existing churches start with no roles until first person creation or explicit POST. Accepted to avoid cross-schema backfill; lazy seeding resolves default roles on first person write.
- [Role code immutability and references] `people.family_role` has no `ON UPDATE` cascade on the composite FK; changing a role code would require coordinated person updates and is deferred with the non-goals. This matches current immutable-code behavior.
- [Seeding race and persistence-context clearing] Concurrent `ChurchCreated` and lazy seeding rely on `ON CONFLICT DO NOTHING`; native queries clear the persistence context, so seeding must run before loading family/role entities. Tests cover idempotency and person creation.
- [Breaking client contract] Enum-typed clients and clients expecting 400 for invalid family-role filters must adapt to string roles and empty-page behavior; documented in proposal/specs and OpenAPI.

## Migration Plan

1. Add V4 migration to create `membership.family_roles`, indexes, default backfill, widen `people.family_role`, drop the old CHECK, and add the composite FK. Flyway runs it transactionally at startup; existing default codes satisfy the new FK.
2. Deploy application code that uses persisted roles, seeds defaults on `ChurchCreated` and lazily on person creation, maps role labels, and uses the fixed roster sort. Existing default person codes remain valid; role labels resolve to default rows.
3. Existing churches with people receive default rows during migration; new churches receive them asynchronously on `ChurchCreated` and lazily before their first person write. Explicit POSTs remain available for custom roles.
4. Roll forward only; if the migration or release fails, the Flyway migration rolls back transactionally and the previous application version can be restored. A manual downgrade would require restoring a database backup because the old CHECK constraint and enum behavior cannot represent custom roles.

## Open Questions

- None blocking. Editing default role labels/order/activation (`PATCH`) and a public family-role sort parameter are intentionally deferred; no endpoint contract is fixed here beyond the schema fields.
