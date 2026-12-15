# Proposal

## Why

After `add-membership-family-and-person-reads`, a caller can fetch one family or person but cannot browse or search the church directory. The ADR README already records pagination and list endpoints as a known gap. This change adds church-scoped paged search using the CQRS-lite read contracts from ADR-0018 and a stable `PageResponse<T>` envelope, so list payloads remain light and can evolve independently from detail reads. Tenant isolation still returns 404, never 403 (ADR-0005).

## What Changes

- Add a reusable `PageResponse<T>` read envelope in `crosscutting.web` with content plus page, size, totalElements, totalPages, first, and last.
- Add `GET /membership/people` with optional `name` search and filters for `familyId`, `familyRole`, and `statusCode`; paged and sorted.
- Add `GET /membership/families` with optional `name` search; paged with one-based `page`/`pageSize` and sorted.
- Return `PageResponse<PersonListItemDto>` for people and `PageResponse<FamilySummaryDto>` for families, both query-shaped projections that omit roster, contact, social-network, and audit payloads that a list does not need.
- Define a whitelisted sort contract: families and people by `name`; requested sorts are followed by oldest-updated-first ordering, with no UUID tie-break; default and maximum page sizes.
- Add a Flyway migration only for indexes needed by case-insensitive name search and sort (for example `lower(name)` and `lower(last_name)`), after confirming the query plans.
- Update OpenAPI, integration, repository, mapper/projection, module, and ArchUnit coverage.

### Non-goals

- No full CQRS read store, event sourcing, or separate database; this is contract- and query-level separation only.
- No change to family detail or person detail representations from `add-membership-family-and-person-reads`.
- No roster in family list rows and no contact, social-network, or audit fields in list rows.
- No update, patch, delete, or export endpoints.
- No fuzzy search, full-text ranking, or cross-church search.
- No new cross-module event or Keycloak change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `membership/families`: adds a church-scoped, paged family search with optional name query and a summary read model.
- `membership/people`: adds a church-scoped, paged people search with optional name query, family/role/status filters, and a list read model.

## Impact

- Module: `membership`; `crosscutting.web` gains `PageResponse<T>` (ADR-0001, ADR-0002).
- API: additive GET endpoints under `/membership/families` and `/membership/people`; no breaking change to existing detail or write routes. OpenAPI under ADR-0015.
- Organization scoping: every query is church-scoped from the JWT; no cross-tenant results or counts are returned (ADR-0003, ADR-0004, ADR-0005).
- Keycloak: none; any authenticated user may search, consistent with existing reads.
- Database: Flyway migration required only if query-plan review confirms new indexes are needed; otherwise no schema change (ADR-0009).
- Cross-module events: none (ADR-0012).
- Errors: 400 for invalid sort or filter parameters; paging follows the configured defaults and bounds; 401 unauthenticated; RFC 9457 ProblemDetail (ADR-0013).
- Architecture: all eight ArchUnit rules must pass (ADR-0014); tests follow ADR-0016.
