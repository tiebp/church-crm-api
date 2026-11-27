# Proposal

## Why

Families can be created but no API can add a person to an existing family, so membership data cannot yet be populated. This adds the first church-scoped person write path, reusing existing family and membership status resources while preserving tenant isolation (ADR-0003, ADR-0004, ADR-0005) and Flyway-owned constraints (ADR-0009). Existing status defaults remain event-seeded via ADR-0012; no new event is required.

## What Changes

- Add `POST /membership/families/{familyId}/people` for any authenticated user, creating only a person and its social-network rows inside an existing family in the JWT church.
- Return `201` with the created body and `Location: /people/{id}`; no person GET route is added in this change.
- Accept the documented name, date, family-role, contact, and membership fields; reject invalid input with field-level `400` errors.
- Require an active membership status for the church; seed default statuses idempotently before resolution inside the create transaction.
- Store social networks as child rows persisted in the same transaction; blank optional strings normalize to null.
- Derive `churchId` only from the JWT, ignore any request `churchId`, and return `404` for families outside the caller's church.
- Add a Flyway migration for `membership.people` and `membership.person_social_networks`, with audit columns, indexes, and constraints.
- Update OpenAPI documentation and add unit, integration, module, and ArchUnit tests.

### Non-goals

- No list, get, update, or delete endpoints for people.
- No family creation or mutation; a person is never used to infer or create a family.
- No membership-status creation, listing, update, or deactivation.
- No per-church configuration of family roles or social-network codes.
- No UI work, authentication changes, or Keycloak lifecycle changes.
- No changes to the legacy project or existing durable OpenSpec files.

## Capabilities

### New Capabilities

- `membership/people`: Church-scoped creation of a person inside an existing family, including validation, status resolution, social-network persistence, tenant isolation, and audit fields.

### Modified Capabilities

None.

## Impact

- Module: `membership`; public DTO records in `membership` and implementation in `membership.internal` per ADR-0001 and ADR-0002.
- API: new POST-only route under `/membership/families/{familyId}/people`; `Location` remains `/people/{id}`. No other person routes are exposed.
- Organization scoping: `familyId` is a path variable validated against the JWT church via `@OrganizationId UUID`; cross-tenant families and statuses return `404` (ADR-0004, ADR-0005).
- Keycloak: no user lifecycle or role changes; only a valid JWT is required, consistent with family creation.
- Database: new Flyway migration required (ADR-0009); same-schema composite FK from people to families, same-schema FK from social-network rows to people with cascade delete, and no cross-schema FK.
- Cross-module events: none; existing `ChurchCreated` seeding supplies statuses (ADR-0012).
- Error format: RFC 9457 ProblemDetail via existing base exceptions (ADR-0013); field-level errors for validation, `404` for family lookup, `401` for missing or invalid JWT, and generic `500`.
- Architecture: all 8 ArchUnit rules must pass (ADR-0014); OpenAPI bearer-jwt documentation required (ADR-0015); tests follow the four levels in ADR-0016.
