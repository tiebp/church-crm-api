# Design

## Context

See `proposal.md` for motivation and the two delta specs for behavior. This change builds on `add-membership-family-and-person-reads`, which introduces ADR-0018, the write/read DTO split, `FamilyDto` with a roster, and `PersonDto`. Existing indexes are `idx_families_church_id`, `idx_families_unique_name_per_church` on `(church_id, lower(name))`, `idx_people_church_id`, `idx_people_family_id`, and `idx_people_status_code`. This change adds the first `Pageable` endpoints. Tenant and error rules come from ADR-0003, ADR-0004, ADR-0005, and ADR-0013; Flyway remains the schema source of truth (ADR-0009).

## Goals / Non-Goals

**Goals:**

- Add church-scoped paged search for families and people.
- Reuse the write/read separation from ADR-0018 with query-shaped list read models.
- Establish one stable `PageResponse<T>` envelope and one sort/paging contract.
- Keep list payloads free of rosters, contact data, social networks, and audit fields.

**Non-Goals:**

- No full CQRS read store, event sourcing, or separate database.
- No fuzzy/full-text ranking, no cross-church search, no export.
- No change to family detail or person detail reads from the previous change.
- No update, patch, or delete endpoints.
- No mandatory schema change; indexing is driven by measured need.

## Decisions

### 1. Use a generic `PageResponse<T>` envelope

Add `PageResponse<T>` in `crosscutting.web` with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`. Requests use the configured one-based `page` and `pageSize` parameters; `PageResponse` exposes Spring Data's zero-based page index. Default size is 20 and maximum is 100. Return it from both search endpoints.

Why: a project-owned record is a stable contract, while serializing Spring Data `Page` exposes internal structure and is discouraged. Alternatives: module-specific `PeopleDto`/`FamiliesDto` wrappers (rejected as duplicated envelope code); bare lists (rejected because they cannot carry totals and are hard to extend).

### 2. List read models are query-shaped

Families return `PageResponse<FamilySummaryDto>` with `id`, `churchId`, `name`, `address`, and `weddingDate`. People return `PageResponse<PersonListItemDto>` with `id`, `name`, `familyId`, `familyName`, `familyRole`, `dateOfBirth`, and `membershipInfo` containing `statusCode` and current `statusLabel`. Neither list model includes a roster, contact information, social networks, or audit fields.

Why: a family search must not pay for rosters, and a people directory does not need contact or audit payloads. This is the "different models to read" rule from ADR-0018: the default is a paged read DTO, and the list projection replaces it when the default overfetches. Alternatives: `PageResponse<FamilyDto>` with rosters (rejected: payload and PII); `PageResponse<PersonDto>` (rejected: overfetch); one generic summary model (rejected: couples family and person fields).

### 3. Define a small, validated query contract

- Families: optional `name` (case-insensitive contains), one-based `page`, `pageSize`, `sort` limited to `name`; default `updatedAt,asc`, with requested `name` sorts applied first and `updatedAt,asc` appended as the final tie-breaker.
- People: optional `name` (case-insensitive contains on first, middle, or last name), `familyId`, `familyRole`, `statusCode`, `page`, `pageSize`, `sort` limited to `name`; default `updatedAt,asc`, with requested `name` sorts mapped to last name and first name and `updatedAt,asc` appended as the final tie-breaker.
- UUID `id` is never used as a sort tie-breaker because UUID order is not meaningful.
- Invalid sort field/direction or `familyRole` returns a 400 ProblemDetail; unsupported sort fields report `allowedFields`.
- Page and page size are normalized by `application.yml`: page below 1 resolves to the first page, and `pageSize` outside 1-100 resolves to the default or maximum configured size.
- An unknown `statusCode` returns an empty page rather than an error, so status existence in another church is not disclosed.

Why: an explicit whitelist prevents property-injection through sort and makes paging deterministic. Alternatives: Spring's free-form `Sort` (rejected: unsafe and untestable); treating unknown status as 400 (rejected: leaks whether a code exists elsewhere).

### 4. Cross-church filters yield empty pages

Every query is filtered by the JWT church. A `familyId` filter from another church yields an empty page and zero totals, not 404 or 403, because the filter is not a direct resource read and the response discloses nothing. Direct detail reads continue to return 404 per ADR-0005.

Why: consistent with tenant isolation without turning filter values into existence oracles. Alternatives: 404 for a cross-church `familyId` (rejected: noisy and unnecessary for a filter); omit the filter when unauthorized (rejected: surprising and leaky).

### 5. Page entities and load derived associations with the page query

Families page by church plus a specification for the optional name filter. People page by church plus optional Specification predicates; the page query loads each person's family and membership status through the repository entity graph, then maps `PersonListItemDto` rows. Family sorting maps `name` to the family name; person sorting maps `name` to last name and first name. Both append `updatedAt,asc` as the final order, with no UUID tie-break. This keeps query count constant per page without batch follow-up queries.

Why: simple, testable, and avoids N+1 while keeping the optional filters in one Specification. Alternatives: a single JPQL join projection (possible, but more brittle for optional filters); a database view (premature).

### 6. No mandatory index migration; measure first

Existing indexes support church scoping and the family/status filters. Case-insensitive contains search uses a leading wildcard and may scan within a church; sorting by `last_name` has no dedicated index. The change ships without a schema migration and includes a query-plan review with representative data. If p95 latency or plan shape shows a real problem, add a follow-up migration `membership/V4__add_membership_search_indexes.sql` (for example a `(church_id, last_name, first_name)` index and trigram indexes if the deployment allows `pg_trgm`).

Why: avoid an extension or index that the workload may not need; Flyway remains the source of truth when a change is justified (ADR-0009). Alternatives: add trigram indexes up front (rejected: extension and privilege cost); ignore performance (rejected: measured decision instead).

### 7. Security and errors

Both endpoints take `@OrganizationId UUID`, require authentication, and need no specific role. Every query and count is church-scoped. Invalid sort fields/directions and invalid filter values produce 400 ProblemDetail; paging is normalized by configuration; missing authentication produces 401; unexpected failures produce a generic 500 (ADR-0013). List read models intentionally omit PII-heavy fields, reducing exposure.

## Query-plan review (2026-12-05)

Seeded 5,000 families and 50,000 people in one church (a worst case for intra-church scans) and ran `EXPLAIN (ANALYZE, BUFFERS)` against the generated search SQL.

- Family name search with a broad `lower(name) LIKE '%family%'` match: sequential scan plus top-N heapsort, 3.1 ms, 62 shared buffers.
- Person name search with a broad OR match across first, middle, and last name: sequential scan plus top-N heapsort, 31.4 ms, 863 shared buffers; the matching count query took 24.2 ms.
- The planner chose sequential scans because the representative rows all belonged to the searched church; with multiple churches the existing `church_id` indexes remain available for scoping.
- Decision: the measured latency is acceptable for this change, so no V4 migration ships. The leading-wildcard contains predicates and case-sensitive `last_name` sort remain candidates for a follow-up `(church_id, last_name, first_name, id)` or `pg_trgm` migration only if production p95 or a larger dataset shows a real problem.

## Risks / Trade-offs

- [Contains search can scan within a church] -> Measure with representative data; add a targeted index migration only if needed.
- [List projections omit audit fields] -> Audit recording is unchanged; detail reads still expose audit, and list contracts can add fields later without breaking clients.
- [Cross-church filter returns an empty page] -> Documented behavior; no data or counts leak, and detail reads still return 404.
- [This change depends on the previous one] -> Merge `add-membership-family-and-person-reads` first; the list models assume the ADR-0018 read/write split.
- [Pagination metadata must stay stable] -> One generic record plus integration tests for `first`, `last`, totals, and empty pages.

## Migration Plan

1. Merge the family/person detail-read change and ADR-0018.
2. Add `PageResponse<T>` and list DTOs.
3. Implement repository paging, filters, sorting, and entity-graph association loading; add controllers and OpenAPI annotations.
4. Deploy without a database migration, then run the query-plan review; add the optional index migration only if measurements justify it.
5. Roll back by removing the endpoints and envelope; no data changes are involved.

## Open Questions

None.
