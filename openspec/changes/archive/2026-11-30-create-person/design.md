# Design

## Context

See `proposal.md` for motivation and `specs/membership/people/spec.md` for the behavior contract. The `membership` module already owns families and membership statuses, seeds status defaults from `ChurchCreated`, and exposes POST-only family/status endpoints. Tenant identity comes from the JWT `organization_id` claim via `@OrganizationId UUID` (ADR-0003, ADR-0004); cross-tenant access returns 404 (ADR-0005). Flyway is the schema source of truth (ADR-0009), entities use UUID ids with an embedded `Audit` and no inheritance (ADR-0010), API DTOs are immutable records mapped with MapStruct (ADR-0011), errors use ProblemDetail (ADR-0013), and the eight ArchUnit rules apply (ADR-0014).

## Goals / Non-Goals

**Goals:**

- Add one creation-only endpoint that persists a person and its social networks atomically inside an existing family.
- Keep church scoping derived solely from the JWT and reuse the existing active-status configuration.
- Normalize optional blank inputs to null and return field-level errors for all business validation.
- Enforce cross-entity consistency in the `membership` schema without adding cross-schema foreign keys.

**Non-Goals:**

- No new Spring Modulith module, no new domain event, and no change to Keycloak or the user lifecycle.
- No family or membership-status write API.
- No person list, get, update, or delete route; `Location` may point to a future read route that is not implemented here.
- No address value object; `contactInfo` is the only optional contact container and is null when omitted.

## Decisions

### 1. Implement inside the `membership` module

Public request/response records live in `membership`; entity, repository, mapper, service, and controller live in `membership.internal` per ADR-0001 and ADR-0002. A separate `people` module was considered and rejected: it would add a module boundary for a write that only depends on two existing `membership` aggregates and would force an unnecessary public API or event just to read family name and status label.

Cross-module events are unchanged. Existing `ChurchCreated` handling supplies default statuses under ADR-0012; this change reuses that seeding logic synchronously inside creation rather than publishing a new event.

### 2. Nest creation under the family path

The route is `POST /membership/families/{familyId}/people`, with `Location: /people/{id}`. Making `familyId` a path variable means a missing identifier is a routing 404 and a nonexistent or cross-tenant family is also 404, satisfying the acceptance criteria without special-casing null body fields. The alternative `POST /people` with `familyId` in the body was rejected because a missing body id is naturally a 400 field error. Supporting both routes was rejected as redundant API surface.

### 3. Order work inside one transaction

`PersonService.create` is `@Transactional` and performs work in this order: seed defaults, resolve the family, resolve the active status, validate remaining business rules, save and flush the person with its JSONB social networks. Seeding is called first because the existing native seed query clears the persistence context; loading family or status entities before it would leave them detached. All repository calls use default `REQUIRED` propagation, so a later `NotFoundException` or `ValidationException` rolls back the seeded rows as well as the person row. Failures therefore persist nothing while still making defaults available before resolution.

### 4. Use scalar references and embedded value objects

`Person` holds a UUID `id`, `churchId`, `familyId`, embedded name, contact, and membership-info value objects, optional dates, and an embedded `Audit`. The embedded `PersonContactInfo` stores social networks as a `Map<String, String>` mapped to a JSONB column, keyed by network code. The entity uses no inheritance and no child social-network entity. `familyName` and `statusLabel` are read from the resolved family/status entities and placed only on the response DTO; they are not persisted on the person. MapStruct maps entity/DTO boundaries and flattens audit fields, consistent with ADR-0010 and ADR-0011.

### 5. Split validation between records and service

Bean Validation on the immutable records handles required fields, lengths, patterns, email syntax, and nullability. Record compact constructors trim strings and normalize blank optional strings to null before validation. The service handles rules that need resolved church data or cross-field judgment: future dates, allowed social-network codes and handle lengths, and status existence/active state. Those failures throw `ValidationException` with `fieldErrors` so the existing handler returns 400 ProblemDetail under ADR-0013. Family lookup failures throw `NotFoundException` to guarantee 404, never 403, under ADR-0005.

### 6. Enforce database constraints in `membership`

The new Flyway migration creates `membership.people` with audit columns, indexes on `church_id`, `family_id`, and `status_code`, and a JSONB `social_networks` column. Additive unique indexes on `membership.families(church_id, id)` and `membership.membership_statuses(church_id, code)` enable same-schema composite FKs from `people` to those tables. No social-network child table is created and no cross-schema FK is introduced, per ADR-0009. Active-status enforcement remains in the service because a simple FK cannot express the active flag.

### 7. Verify with the existing four test levels

Unit tests cover DTO normalization, mapper behavior, and service validation/branching. Repository and controller integration tests use real PostgreSQL and JWT helpers to prove tenant scoping, rollback behavior, response body, and `Location`. A module test covers default-status availability with duplicate seeding. An OpenAPI test asserts only the nested POST operation exists, and `ArchitectureTest` enforces all eight rules under ADR-0014 and ADR-0016.

## Risks / Trade-offs

- [Seeding clears the persistence context] -> Seed before loading family/status and keep only scalar values from those entities afterward.
- [Composite FKs couple person writes to family/status rows] -> All referenced rows are already resolved in the same church before save; no family/status mutation endpoints are added in this change.
- [Active status cannot be enforced by a simple FK] -> Resolve status through an active-scoped repository query and return a field-level 400 otherwise.
- [Location points to an unimplemented GET route] -> Keep the brief's `/people/{id}` contract and document that the read route is a later use case.
- [Blank strings could be mistaken for valid optional values] -> Normalize in record compact constructors before Bean Validation runs.

## Migration Plan

1. Add `membership/V3__create_people_and_social_networks_table.sql` before code that references the table.
2. Create the people table with audit columns, indexes, a JSONB `social_networks` column, and same-schema FKs; add the two supporting unique indexes on existing `membership` tables.
3. Deploy the migration without a data backfill; no existing rows need changing.
4. Roll back by dropping the new tables and the additive indexes if deployment must be reversed before release.
5. Run `./mvnw clean compile`, `./mvnw test -Dtest=ArchitectureTest`, and the relevant unit, integration, and module tests.
