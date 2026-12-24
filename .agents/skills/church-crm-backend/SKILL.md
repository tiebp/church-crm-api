---
name: church-crm-backend
description: 'Project-specific backend conventions for church-crm-api: Spring Boot 4, Spring Modulith, Spring Data JPA, MapStruct, DTOs, membership search/pagination/sorting, typed domain exceptions, service validation rules, database constraint conflict mapping, tests, and verification. Use whenever adding or changing backend code, endpoints, repositories, DTOs, or tests in this repository; this skill overrides conflicting generic guidance from pinned upstream skills.'
---

# Church CRM API backend conventions

This repository has project-specific conventions recorded in `docs/adr/` and
implemented in `src/main/java`. When guidance conflicts, resolve in this order:

1. **Current code precedent** (especially `membership`).
2. **ADRs** in `docs/adr/`.
3. This skill's project overrides.
4. Pinned generic skills (`.agents/skills/java-springboot`,
   `.agents/skills/jpa-patterns`, `.agents/skills/modular-monolith`,
   `.agents/skills/java-junit`).

Do not edit skills listed in `skills-lock.json`; they are hash-pinned
upstream skills. Project-specific rules belong here and in ADRs.

## Required workflow

1. Read the relevant ADR first; see `docs/adr/README.md`.
2. Read the closest existing implementation in `membership` (or the owning
   module) before writing new code.
3. Follow `AGENTS.md` templates and use Serena MCP tools for file operations.
4. Run:
   - `./mvnw clean compile`
   - `./mvnw test -Dtest=ArchitectureTest,ChurchCrmApiApplicationTests`
   - the relevant tests, then the full `./mvnw test` when behavior changes
     (integration tests require PostgreSQL and Keycloak).

## Paged search, filtering, and sorting (ADR-0019)

Use the membership search implementation as the reference:

- **Envelope:** return `PageResponse<T>` from `crosscutting.web`; never return
  Spring Data `Page<T>` directly.
- **Paging:** HTTP `page`/`pageSize` are one-based and normalized by
  `application.yml` (`default 20`, `max 100`); `PageResponse.page` is
  zero-based.
- **Filter:** create an immutable `*SearchFilter` record in the module's public
  package with `@Schema` descriptions. Bind it in the controller with
  `@ParameterObject @ModelAttribute`; keep `@Parameter(hidden = true) Pageable`
  and `@OrganizationId UUID`.
- **OpenAPI:** annotate list endpoints with `@PaginationQueryParams` and an
  explicit `@Parameter` describing allowed `sort` values.
- **Sort whitelist:** create `*SortResolver implements SortResolver` (and any
  related sort-field definitions) in the owning capability's `.resolvers`
  subpackage (ADR-0022), mapping public sort names to entity `Sort`
  expressions. Call `PageableSortResolver.resolve(pageable, resolver)` at the
  start of the search service method. Never pass free-form `Sort` to the
  repository.
- **Default ordering:** `audit.updatedAt,asc` via `SortDefaults`; it is both
  the default and the final tie-breaker. Do not add a UUID tie-breaker.
- **Errors:** unsupported sort throws `InvalidSortException` (extends
  `ValidationException`) and returns 400 with `allowedFields`. Cross-church
  resource filters and unknown status codes return an empty page, not 404/400.
- **Query:** compose a `Specification` with `GenericConjunction.conjunction()`
  plus a church predicate and optional filters. Extend
  `JpaRepository` + `JpaSpecificationExecutor`; page with
  `findAll(Specification, Pageable)`. Use `@EntityGraph` on the overridden
  `findAll` for to-one associations so page + count statement count stays
  constant; test it with Hibernate statistics as in
  `PersonSearchQueryCountTest`.
- **List read models:** return query-shaped DTOs (for example
  `FamilySummaryDto`, `PersonListItemDto`) in the public package; omit heavy
  or PII fields such as rosters, contact data, social networks, and audit
  fields. Map only the page content; use `PageResponse.of(list, page)` or
  `PageResponse.from(page)`.

## Read queries and EntityGraph (default)

Use `EntityGraph` by default for read paths so an operation avoids N+1 loads and
unnecessary database round trips:

- **Single query default:** load the aggregate and its required associations in
  one query with `@EntityGraph` or an explicit fetch graph. Do not make more
  than one database trip for a read operation unless it is justified in the
  design or explicitly documented in the change. Assert the expected statement
  count with Hibernate statistics (for example `FamilyGetQueryCountTest`).
- **Detail and roster reads:** load collections and their nested to-one
  associations in the same graph, for example
  `FamilyRepository.findByChurchIdAndId(churchId, id, Sort)` with `address`,
  `audit`, `people`, `people.family`, `people.familyRoleConfig`, and
  `people.membershipStatus`. Map the loaded collection directly; do not add a
  service helper that performs a second roster query.
- **Sorting an EntityGraph collection:** Spring Data resolves `Sort` paths from
  the repository root, so collection sort properties must be prefixed with the
  collection path. `FamilyRosterSort.FAMILY_ORDER` uses `people.*` for the
  `Family` query; `PersonRepository` roster queries use the unprefixed
  `FamilyRosterSort.ORDER`. Verify actual SQL ordering and statement count.
- **Paged reads:** keep the ADR-0019 override of `findAll(Specification,
  Pageable)` with `@EntityGraph` for to-one associations so page and count
  statement counts stay constant and covered by query-count tests.

## Module-level facades and shared value objects (ADR-0022)

- **Facade contract:** when another module needs a synchronous read/validation
  contract, expose a `*Facade` interface in the module public root and implement
  it with an internal `*FacadeService` at `{module}.internal` root, even when
  the module has capability subpackages. The facade delegates to capability
  services and contains no domain logic. Example: `OrganizationFacade` →
  `organization.internal.OrganizationFacadeService` →
  `CongregationService`.
- **Shared value objects:** embedded value objects shared by sibling
  capabilities stay with the capability that owns their persisted model;
  sibling capabilities may import them within `.internal` (for example
  `organization.internal.congregation.Address`).

## Typed domain exceptions (ADR-0021)

Represent each distinct service-layer domain error with a top-level exception
class in the owning capability's `.errors` subpackage (ADR-0021, ADR-0022):

- **Extend the right base:** use `ValidationException` (400),
  `ConflictException` (409), or `NotFoundException` (404) from
  `crosscutting.web`; use `RuntimeException` directly only for internal
  failures that should remain generic 500 responses (for example
  `KeycloakUserCreationException` in `identity.internal.errors`). Do not add
  an intermediate abstract domain-exception layer.
- **Encapsulate fixed contract details:** constructors own the fixed
  message/field/conflict-type/conflict-value strings; pass dynamic values as
  constructor arguments (`new FamilyNameAlreadyExistsException(dto.name())`,
  `new UserNotFoundException(id)`). No setters or caller-supplied message
  strings.
- **Throw typed classes from services/resolvers:** do not construct raw
  `ValidationException`, `ConflictException`, or `NotFoundException` with
  inline strings in services, constraint resolvers, or `ConflictSafeSave`
  fallbacks. Reuse the same typed exception between pre-checks and resolvers
  (for example `FamilyNameAlreadyExistsException`).
- **Keep the handler unchanged:** `GlobalExceptionHandler` maps subclasses via
  their base type (ADR-0013). Preserve existing messages, field keys, conflict
  metadata, and status codes unless a separate API change is intended.
- **Tests:** assert the specific exception subtype plus metadata; keep
  integration tests checking HTTP status and ProblemDetail shape. Reference
  implementations: `PersonService`/`PersonServiceTest`, `FamilyService`/
  `FamilyNameConflictResolver`, `MembershipStatusService`,
  `IUserService`/`UserServiceTest`.
- **Internal placement:** typed exceptions live in
  `{module}.internal[.{capability}].errors` as implementation types (ADR-0022);
  promote to public module API only if another module needs them.
- **Remaining cross-cutting debt:** `OrganizationIdArgumentResolver` still
  throws raw `UnauthorizedException` strings for JWT claim errors; type those
  separately if error-specific auth handling is needed.

## Service validation rules (ADR-0023)

Use ordered validation rules for service-level and cross-field checks; keep
Bean Validation annotations on write DTOs for request-shape checks.

- **Rule contract:** implement `ValidationRule<WriteDto>` in
  `crosscutting.web`, returning
  `Optional<? extends ValidationException>` (`Optional.empty()` when valid or
  one typed validation exception from the capability's `.errors` subpackage).
  Do not use checked exceptions or aggregate inside a rule; unexpected runtime
  failures must be thrown directly, not returned.
- **Placement and purity:** add each rule as a `@Component` in the owning
  capability's `.validators` subpackage (ADR-0022). Rules read DTO fields only;
  never query repositories, load entities, call services, start transactions,
  or log payloads. Existence, uniqueness, status, and tenant-ownership lookups
  stay in the service.
- **Ordering:** annotate rule classes with `@Order` (for example 0, 100, 200)
  to state precedence explicitly. Spring injects the ordered list; rule order
  determines aggregate error order and the first `fieldErrors` message.
- **Service wiring:** inject `List<ValidationRule<WriteDto>>` via constructor
  and call `ValidationRuleResolver.validateAggregated(dto, rules)` before side
  effects, seeding, lookups, or persistence when all independent field errors
  should be returned; use `validateFailFast(dto, rules)` when only the first
  failure should be returned. Never inject an untyped rule list, generic
  registry, or `ApplicationContext`.
- **Typed exceptions:** rules return or throw the same typed exceptions used by
  the service (ADR-0021), preserving HTTP status, ProblemDetail shape, and
  field keys. Changing rule order or the first reported error is an API change.
- **Aggregation:** `validateAggregated(...)` evaluates all rules and collects
  field-level `ValidationException` failures. One failure is rethrown
  unchanged; multiple failures become `AggregateValidationException`. The
  ProblemDetail keeps `fieldErrors` (first message per field) and adds an
  ordered `errors` array of `{field, message}` entries when more than one error
  exists. Fieldless validation exceptions fail fast; unexpected runtime
  exceptions thrown by a rule propagate immediately. `validateFailFast(...)`
  stops at the first returned exception for callers that need precedence or
  dependent checks.
- **Reference implementation:** `PersonService.create` injects six
  `ValidationRule<PostPersonDto>` components in
  `membership.internal.people.validators`; `PersonValidationRulesTest` and
  `PersonServiceTest` cover the rules and wiring, and
  `ValidationRuleResolverTest` covers aggregation and fail-fast behavior.

## Database constraint conflicts (ADR-0020)

When a write can violate a Flyway-defined unique or partial-unique constraint,
follow the composable resolver pattern instead of parsing SQL in services:

- **Pre-checks stay in the service:** keep friendly existence/default checks
  before saving; they are advisory because concurrent requests can race.
- **Save through the helper:** inject
  `List<ConstraintViolationResolver<WriteDto>>` via constructor injection and
  call
  `ConflictSafeSave.saveAndFlush(() -> repository.saveAndFlush(entity), dto, conflictResolvers, fallback)`.
  `saveAndFlush` makes constraint failures surface during the mapped call.
  Do not catch `DataIntegrityViolationException` or inspect SQL messages in
  services, and do not add an abstract base service/template-method wrapper.
- **One resolver per constraint:** add an `@Component` implementing
  `ConstraintViolationResolver<WriteDto>` from `crosscutting.web` in the owning
  capability's `.resolvers` subpackage (ADR-0022). The resolver owns its
  index-name constant, checks
  `ex.getMostSpecificCause().getMessage()`, and returns
  `Optional.of(baseApiException)` for its constraint or `Optional.empty()`
  otherwise. It must not query repositories or perform pre-checks.
- **Contract:** return `Optional<RuntimeException>` (all project base
  exceptions are runtime; checked root exceptions are out of scope). Multiple
  resolvers may target one WriteDto. First match wins, so keep matching
  predicates disjoint or order overlapping resolvers explicitly.
- **Fallback:** pass a service-specific `RuntimeException` instance (usually
  `ConflictException`) as the fallback, not a message string. The fallback
  carries no original `DataIntegrityViolationException` cause; add the cause
  in a resolver if diagnostics need it.
- **Reference implementations:** `FamilyService` +
  `FamilyNameConflictResolver`, and `MembershipStatusService` +
  `MembershipStatusCodeConflictResolver` /
  `MembershipStatusDefaultConflictResolver`.
- **Tests:** cover resolver match/no-match, resolver-chain first-match and
  empty results, helper success/resolved/fallback paths, and service resolved
  and generic-fallback conflicts (see `ConflictSafeSaveTest`,
  `ConstraintViolationExceptionResolverTest`, `FamilyServiceTest`,
  `MembershipStatusServiceTest`).

## Overrides for pinned generic skills

- **`java-springboot/references/data.md`:** do not follow "always sort on a
  stable, unique column (`Sort.by(\"id\")`)" or manual `Math.min(size, 100)`
  capping for search endpoints. Use `PageableSortResolver` (default
  `audit.updatedAt,asc`) and `application.yml` paging normalization. Prefer
  `Specification` + `@EntityGraph` + mapper over interface projections unless
  the existing module uses projections.
- **`jpa-patterns`:** entities in this project use UUID PKs, embedded
  `Audit audit = new Audit()`, `@EntityListeners(AuditingEntityListener.class)`,
  and no inheritance (ADR-0010). Do not introduce `Long` IDs, direct
  `@CreatedDate` fields, or ad-hoc paging/sorting.
- **`modular-monolith`:** Java `package-private` is not the module boundary.
  Spring Modulith `ApplicationModules.verify()` (in
  `ChurchCrmApiApplicationTests`) protects `.internal` from other modules.
  Public types inside `{module}.internal/` are acceptable when needed by
  sibling internal subpackages, Spring/MapStruct/JPA, or tests; public API
  types belong only in `{module}/` or `@NamedInterface` packages.
- **`java-junit`:** integration tests use real PostgreSQL/Keycloak via Docker
  Compose (no Testcontainers), as recorded in ADR-0016. Follow existing test
  naming and package placement; add query-count tests for paged read changes.

## Visibility

- Never expose another module's `.internal` package; add public contracts in
  the module root package only when they are part of the module API.
- Do not add `@VisibleForTesting` or move tests just to chase package-private
  visibility; prefer code precedent and ADR-0002.
- Entities, repositories, mappers, services, controllers, and specifications
  live at the capability root under `{module}.internal[.{capability}]`.
- Place typed exceptions in `.errors`, sort/constraint resolvers in
  `.resolvers`, Bean Validation and `ValidationRule` components in
  `.validators`, and optional configuration in `.config` (ADR-0022). Create
  nested subpackages only when they contain types, and never expose them as
  public module API.

## Before finishing

- [ ] ADR updated if a new cross-cutting pattern was introduced or changed.
- [ ] Read paths use EntityGraph by default; any multi-query read is justified
      in the design or change, and query-count tests cover the expected number
      of statements.
- [ ] Module-level public contracts follow the `*Facade` / internal
      `*FacadeService` pattern (ADR-0022).
- [ ] Internal types follow ADR-0022: core lifecycle types at the capability
      root, exceptions in `.errors`, sort/constraint resolvers in `.resolvers`,
      validation components in `.validators`.
- [ ] `Post*` write DTOs and read models stay separate (ADR-0018).
- [ ] OpenAPI annotations updated for new/changed endpoints (ADR-0015).
- [ ] Database constraint violations mapped via typed
      `ConstraintViolationResolver` + `ConflictSafeSave` instead of
      service-local SQL parsing (ADR-0020).
- [ ] Service/resolver domain errors use typed exception subclasses with
      encapsulated messages and metadata; no raw base exception constructors
      with inline strings (ADR-0021).
- [ ] Service-level validation uses ordered pure `ValidationRule<WriteDto>`
      components in `.validators` and
      `ValidationRuleResolver.validateAggregated(...)` before
      side effects/lookups; use `validateFailFast(...)` when only the first
      failure should be returned (ADR-0023).
- [ ] Controller methods return `ResponseEntity<T>`; `@OrganizationId` is
      `UUID` (ADR-0014).
- [ ] Tests cover happy path, validation errors, cross-tenant isolation
      (404 for detail reads; empty page for filters), and query count when
      paging associations.
- [ ] `./mvnw clean compile`, `ArchitectureTest`, `ChurchCrmApiApplicationTests`,
      and relevant/full tests pass.
