# Proposal

## Why

Family and person creation return `Location` headers that resolve to routes that do not exist, so clients cannot follow a created resource. The same DTO records currently serve write requests and read responses, which lets write-only validation and server-derived fields mix in one contract. Adding church-scoped reads now fixes the broken links and establishes the CQRS-lite contract split recorded in ADR-0018, while preserving the 404-not-403 tenant rule (ADR-0005) and immutable record DTOs (ADR-0011).

## What Changes

- Add ADR-0018 "Separate write and read DTOs" and update `docs/adr/README.md`.
- **BREAKING**: rename write request records (`CreateFamilyDto` to `PostFamilyDto`, `CreatePersonDto` to `PostPersonDto`) and split nested value records into write (`Post*`) and read variants. `FamilyDto` and `PersonDto` become read models.
- **BREAKING**: move person creation from `POST /membership/families/{familyId}/people` to `POST /membership/people`, taking `familyId` in the request body; the `Location` header becomes `/membership/people/{id}`.
- Add `GET /membership/people/{id}` returning the person read model, scoped to the JWT church.
- Add `GET /membership/families/{id}` returning the family read model with an embedded `people` roster of person read models.
- Make family creation's `Location` header real by serving `GET /membership/families/{id}`.
- Resolve `familyName` and the current `statusLabel` on reads, including inactive statuses; batch status lookup for the embedded roster.
- Add church-scoped `FamilyNotFoundException` and `PersonNotFoundException` mapping to 404.
- Update OpenAPI, integration, repository, mapper, service, module, and ArchUnit coverage.

### Non-goals

- No list/search, pagination, filtering, or sorting endpoints; those belong to `add-membership-search`.
- No update, patch, or delete endpoints.
- No Flyway migration, new database table, index, cross-module event, or Keycloak change.
- No refactor of organization, identity, or membership-status DTOs; ADR-0018 applies to new and changed contracts, and those migrate when touched.
- No roster pagination or family member counts.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `membership/families`: adds a church-scoped family detail read with an embedded roster, makes the creation `Location` real, and changes the public DTO contract to write/read separation.
- `membership/people`: moves creation to a flat church-scoped route, adds a church-scoped person detail read, and changes the public DTO contract to write/read separation.

## Impact

- Module: `membership`; public DTOs in `membership`, implementation in `membership.internal` (ADR-0001, ADR-0002).
- API: **BREAKING** DTO renames/splits and person creation route change; additive family/person GET endpoints. OpenAPI under ADR-0015.
- Organization scoping: every read uses `@OrganizationId UUID` and church-scoped repository queries; missing or cross-tenant resources return 404, never 403 (ADR-0003, ADR-0004, ADR-0005).
- Keycloak: none; any authenticated user may read, consistent with creation.
- Database: no Flyway migration; reads use existing `church_id`, `family_id`, and `status_code` indexes.
- Cross-module events: none (ADR-0012).
- Errors: RFC 9457 ProblemDetail via base exceptions (ADR-0013); 400 for invalid request bodies, 401 unauthenticated, 404 for missing or cross-tenant family or person.
- Architecture: all eight ArchUnit rules must pass (ADR-0014); tests follow ADR-0016.
