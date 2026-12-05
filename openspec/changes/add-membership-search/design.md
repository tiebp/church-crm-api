# Design

## Context

See `proposal.md` for motivation and the two delta specs for behavior. This change builds on `add-membership-family-and-person-reads`, which introduces ADR-0018, the write/read DTO split, `FamilyDto` with a roster, and `PersonDto`. Existing indexes are `idx_families_church_id`, `idx_families_unique_name_per_church` on `(church_id, lower(name))`, `idx_people_church_id`, `idx_people_family_id`, and `idx_people_status_code`. No `Pageable` endpoints exist yet. Tenant and error rules come from ADR-0003, ADR-0004, ADR-0005, and ADR-0013; Flyway remains the schema source of truth (ADR-0009).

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

Add `PageResponse<T>` in `crosscutting.web` with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`. Pages are zero-based; default size is 20 and maximum is 100. Return it from both search endpoints.

Why: a project-owned record is a stable contract, while serializing Spring Data `Page` exposes internal structure and is discouraged. Alternatives: module-specific `PeopleDto`/`FamiliesDto` wrappers (rejected as duplicated envelope code); bare lists (rejected because they cannot carry totals and are hard to extend).

### 2. List read models are query-shaped

Families return `PageResponse<FamilySummaryDto>` with `id`, `churchId`, `name`, `address`, and `weddingDate`. People return `PageResponse<PersonListItemDto>` with `id`, `name`, `familyId`, `familyName`, `familyRole`, `dateOfBirth`, and `membershipInfo` containing `statusCode` and current `statusLabel`. Neither list model includes a roster, contact information, social networks, or audit fields.

Why: a family search must not pay for rosters, and a people directory does not need contact or audit payloads. This is the "different models to read" rule from ADR-0018: the default is a paged read DTO, and the list projection replaces it when the default overfetches. Alternatives: `PageResponse<FamilyDto>` with rosters (rejected: payload and PII); `PageResponse<PersonDto>` (rejected: overfetch); one generic summary model (rejected: couples family and person fields).

### 3. Define a small, validated query contract

- Families: optional `q` (case-insensitive contains on `name`), `page`, `size`, `sort` limited to `name`; default `name,asc`.
- People: optional `q` (case-insensitive contains on first, middle, or last name), `familyId`, `familyRole`, `statusCode`, `page`, `size`, `sort` limited to `lastName`, `firstName`, or `createdAt`; default `lastName,asc` then `firstName,asc` then `id,asc`.
- Invalid page, size, sort field/direction, or `familyRole` returns a 400 ProblemDetail with `fieldErrors` through `ValidationException`.
- An unknown `statusCode` returns an empty page rather than an error, so status existence in another church is not disclosed.

Why: an explicit whitelist prevents property-injection through sort and makes paging deterministic. Alternatives: Spring's free-form `Sort` (rejected: unsafe and untestable); treating unknown status as 400 (rejected: leaks whether a code exists elsewhere).

### 4. Cross-church filters yield empty pages

Every query is filtered by the JWT church. A `familyId` filter from another church yields an empty page and zero totals, not 404 or 403, because the filter is not a direct resource read and the response discloses nothing. Direct detail reads continue to return 404 per ADR-0005.

Why: consistent with tenant isolation without turning filter values into existence oracles. Alternatives: 404 for a cross-church `familyId` (rejected: noisy and unnecessary for a filter); omit the filter when unauthorized (rejected: surprising and leaky).

### 5. Page entities, then batch-resolve derived fields

Families page directly by church and name. People page by church plus optional filters; for each page, collect family ids and status codes, then run one family query and one status query and assemble `PersonListItemDto` rows. Sorting maps whitelisted names to entity properties with an id tie-break. This keeps query count constant per page.

Why: simple, testable, and avoids complex join projections while still avoiding N+1. Alternatives: a single JPQL join projection (possible, but more brittle for optional filters); a database view (premature).

### 6. No mandatory index migration; measure first

Existing indexes support church scoping and the family/status filters. Case-insensitive contains search uses a leading wildcard and may scan within a church; sorting by `last_name` has no dedicated index. The change ships without a schema migration and includes a query-plan review with representative data. If p95 latency or plan shape shows a real problem, add a follow-up migration `membership/V4__add_membership_search_indexes.sql` (for example a `(church_id, last_name, first_name, id)` index and trigram indexes if the deployment allows `pg_trgm`).

Why: avoid an extension or index that the workload may not need; Flyway remains the source of truth when a change is justified (ADR-0009). Alternatives: add trigram indexes up front (rejected: extension and privilege cost); ignore performance (rejected: measured decision instead).

### 7. Security and errors

Both endpoints take `@OrganizationId UUID`, require authentication, and need no specific role. Every query and count is church-scoped. Invalid parameters produce 400 ProblemDetail; missing authentication produces 401; unexpected failures produce a generic 500 (ADR-0013). List read models intentionally omit PII-heavy fields, reducing exposure.

## Risks / Trade-offs

- [Contains search can scan within a church] -> Measure with representative data; add a targeted index migration only if needed.
- [List projections omit audit fields] -> Audit recording is unchanged; detail reads still expose audit, and list contracts can add fields later without breaking clients.
- [Cross-church filter returns an empty page] -> Documented behavior; no data or counts leak, and detail reads still return 404.
- [This change depends on the previous one] -> Merge `add-membership-family-and-person-reads` first; the list models assume the ADR-0018 read/write split.
- [Pagination metadata must stay stable] -> One generic record plus integration tests for `first`, `last`, totals, and empty pages.

## Migration Plan

1. Merge the family/person detail-read change and ADR-0018.
2. Add `PageResponse<T>` and list DTOs.
3. Implement repository paging, filters, sorting, and batch resolution; add controllers and OpenAPI annotations.
4. Deploy without a database migration, then run the query-plan review; add the optional index migration only if measurements justify it.
5. Roll back by removing the endpoints and envelope; no data changes are involved.

## Open Questions

None.
