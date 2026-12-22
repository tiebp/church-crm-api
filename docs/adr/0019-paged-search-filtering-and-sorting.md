# ADR-0019: Paged search, filtering, and sorting

- **Status:** Accepted
- **Date:** 2026-12-15
- **Deciders:** Church CRM team
- **Supersedes:** —
- **Superseded by:** —

## Context

The membership module added the first paged list endpoints
(`GET /membership/families` and `GET /membership/people`). The implementation
established a project-wide shape for filters, paging, sorting, and list read
models, but the rationale lived only in archived OpenSpec design notes. Without
an ADR, new endpoints can drift toward raw Spring Data `Page`/`Sort`, unsafe
free-form sort properties, or per-endpoint paging envelopes.

The system is a modular monolith with one PostgreSQL database and no read
store. A paged read still runs in the same database and transaction as writes
(ADR-0018). Organization scope comes from the JWT (ADR-0003, ADR-0004), and
cross-tenant behavior must not leak existence or totals (ADR-0005).

## Decision

Use one shared contract and implementation pattern for paged search endpoints.

### Response envelope

- Use `PageResponse<T>` from `crosscutting.web` for every paged response. It
  exposes `content`, `page`, `size`, `totalElements`, `totalPages`, `first`,
  and `last`.
- HTTP requests use one-based `page` and `pageSize` parameters configured in
  `application.yml` (`spring.data.web.pageable.one-indexed-parameters: true`,
  default size 20, maximum size 100). Out-of-range values are normalized by
  Spring Data's pageable argument resolver (page below 1 becomes the first
  page; size above 100 becomes the maximum).
- `PageResponse.page` is zero-based, matching Spring Data's `Page.getNumber()`.
- Services return `PageResponse<T>`. Use `PageResponse.from(page)` when the page
  content is already the response model and `PageResponse.of(list, page)` when
  the page entities are mapped to query-shaped DTOs.

### Request shape

- Filters are immutable query records in the module's public package
  (`FamilySearchFilter`, `PersonSearchFilter`) with `@Schema` documentation;
  they contain no validation that duplicates business rules.
- Controllers bind filters with `@ParameterObject @ModelAttribute` and accept
  `@Parameter(hidden = true) Pageable pageable` plus `@OrganizationId UUID`.
  Use `@PaginationQueryParams` and an explicit `@Parameter` for `sort` to keep
  the OpenAPI documentation accurate (ADR-0015).
- Null or blank optional filter values are treated as absent. Missing optional
  filters do not produce errors.
- A filter that references another church's resource (for example `familyId`)
  or an unknown status code returns an empty page with zero totals. Filter
  values are not direct resource reads and must not become 404 or 400
  existence oracles (ADR-0005).

### Sort whitelist and ordering

- Each searchable entity owns a `SortResolver` implementation in its
  capability's `.resolvers` subpackage
  (`{module}.internal[.{capability}].resolvers`, ADR-0022;
  `FamilySortResolver`, `PersonSortResolver`). The resolver exposes a map from
  public API sort names to entity `Sort` expressions; multiple entity
  properties can be composed for one public name (people `name` maps to last
  name then first name).
- Services call
  `PageableSortResolver.resolve(pageable, resolver)` before querying. It
  validates every requested property/direction with `SortValidator`, maps the
  requested sort, and appends the default order.
- Unsupported sort fields throw `InvalidSortException`, which extends
  `ValidationException` and is handled as HTTP 400 with the allowed public sort
  fields reported in the `allowedFields` property (ADR-0013).
- The default order is `audit.updatedAt,asc` (`SortDefaults`). Requested sort
  orders are applied first and `audit.updatedAt,asc` is appended as the final
  tie-breaker. `audit.updatedAt` is the embedded audit path from ADR-0010;
  changing the audit shape changes this contract.
- UUIDs are deliberately not used as a sort tie-breaker because UUID order is
  not meaningful. The accepted trade-off is that rows with identical
  `audit.updatedAt` values have no guaranteed relative order.

### Query and read-model shape

- Compose filters with Spring Data `Specification` predicates starting from
  `GenericConjunction.conjunction()`; always include the church-scoped
  predicate. Optional filters add predicates only when present.
- Repositories extend `JpaRepository` and `JpaSpecificationExecutor`. Page by
  calling `findAll(Specification<Entity>, Pageable)` and keep list queries free
  of collection fetches that would force in-memory paging.
- When a list row needs a to-one association, override
  `findAll(Specification, Pageable)` with `@EntityGraph` (as
  `PersonRepository` does for `family` and `membershipStatus`) so the page and
  count queries stay constant per page. Tests assert the statement count with
  Hibernate statistics.
- Use query-shaped read models in the module's public package for list
  responses (`FamilySummaryDto`, `PersonListItemDto`, and nested list records
  such as `PersonListMembershipInfoDto`) per ADR-0018. Detail read models may
  include heavier fields that list responses must omit.
- Map entities to list DTOs in the module's MapStruct mapper; derived display
  values (for example `familyName` and `statusLabel`) are resolved by the query
  or loaded associations, not by per-row follow-up queries.

### Search indexes

- Name search uses case-insensitive contains predicates. Leading-wildcard
  `LIKE` predicates scan within the church filter and may not use a regular
  B-tree index.
- A query-plan review on 2026-12-05 with 5,000 families and 50,000 people in
  one church measured acceptable latency (family ~3.1 ms, people ~31.4 ms) and
  no dedicated search index migration was shipped. Add targeted indexes or
  `pg_trgm` only when production measurements justify a Flyway migration
  (ADR-0009), for example `(church_id, last_name, first_name)` or trigram
  indexes.

## Consequences

### Positive

- Every paged endpoint has the same request, envelope, error, and ordering
  behavior.
- Sort injection is prevented by an explicit per-entity whitelist.
- Tenant isolation applies to totals and page content; filters never disclose
  cross-tenant existence.
- List queries stay constant per page and list payloads stay small because
  read models are query-shaped.
- Search behavior is testable at unit (resolvers), integration (HTTP), and
  query-count levels.

### Negative / trade-offs

- Each new searchable entity needs a `SortResolver` and a search filter record
  in addition to its controller/service/mapper changes.
- `PageResponse` and paging query parameters must be documented explicitly in
  OpenAPI; Spring Data does not infer the project envelope.
- Default ordering on `audit.updatedAt` is stable only when update timestamps
  differ; equal timestamps can return rows in arbitrary order.
- Contains search on names can scan within a church; no trigram index exists
  yet.
- The one-based HTTP page and zero-based response page are intentionally
  different and must be documented for clients.

### Risks and follow-ups

- Apply this pattern to remaining list endpoints (identity and
  membership-status listings) when they need paging.
- Revisit deterministic tie-breaking (for example a meaningful stable business
  key) if equal `audit.updatedAt` rows cause pagination anomalies in practice.
- Re-evaluate search indexes when production p95 or larger datasets show a
  problem.
- Add an ArchUnit or Modulith rule if new endpoints bypass `PageResponse` or
  `PageableSortResolver`; for now the pattern is enforced by review, tests, and
  this ADR.

## Alternatives considered

- **Return Spring Data `Page<T>` directly** — rejected: exposes framework
  internals and is a less stable public contract.
- **Accept free-form Spring `Sort` properties** — rejected: allows property
  injection and non-whitelisted/unstable fields.
- **Use UUID as the final tie-breaker** — rejected: UUID order is not
  meaningful; `audit.updatedAt` is the chosen default and tie-breaker.
- **Cursor or keyset pagination** — deferred: useful for very large result sets
  but not needed for current church-scoped list sizes.
- **Separate read store / full CQRS** — rejected: disproportionate for a
  single-database modular monolith (ADR-0018).
- **Interface projections or constructor-expression JPQL only** — deferred:
  Specification composition plus entity graph is simpler for optional filters
  and keeps queries in one place.

## Implementation references

- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/PageResponse.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/PaginationQueryParams.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/PageableSortResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/SortResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/SortValidator.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/SortDefaults.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/InvalidSortException.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/GenericConjunction.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/FamilySearchFilter.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonSearchFilter.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/FamilySummaryDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonListItemDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilyController.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilyService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/resolvers/FamilySortResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilySpecification.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonController.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/resolvers/PersonSortResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonSpecification.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonRepository.java`
- `src/main/resources/application.yml` — `spring.data.web.pageable.*`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilySortResolverTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonSortResolverTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/FamilySearchControllerIntegrationTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/PersonSearchControllerIntegrationTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/PersonSearchQueryCountTest.java`
