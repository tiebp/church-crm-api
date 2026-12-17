---
name: church-crm-backend
description: 'Project-specific backend conventions for church-crm-api: Spring Boot 4, Spring Modulith, Spring Data JPA, MapStruct, DTOs, membership search/pagination/sorting, tests, and verification. Use whenever adding or changing backend code, endpoints, repositories, DTOs, or tests in this repository; this skill overrides conflicting generic guidance from pinned upstream skills.'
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
- **Sort whitelist:** create an internal `*SortResolver implements SortResolver`
  mapping public sort names to entity `Sort` expressions. Call
  `PageableSortResolver.resolve(pageable, resolver)` at the start of the search
  service method. Never pass free-form `Sort` to the repository.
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
- Entities, repositories, mappers, services, and controllers live in
  `{module}.internal` (often in capability subpackages).

## Before finishing

- [ ] ADR updated if a new cross-cutting pattern was introduced or changed.
- [ ] `Post*` write DTOs and read models stay separate (ADR-0018).
- [ ] OpenAPI annotations updated for new/changed endpoints (ADR-0015).
- [ ] Controller methods return `ResponseEntity<T>`; `@OrganizationId` is
      `UUID` (ADR-0014).
- [ ] Tests cover happy path, validation errors, cross-tenant isolation
      (404 for detail reads; empty page for filters), and query count when
      paging associations.
- [ ] `./mvnw clean compile`, `ArchitectureTest`, `ChurchCrmApiApplicationTests`,
      and relevant/full tests pass.
