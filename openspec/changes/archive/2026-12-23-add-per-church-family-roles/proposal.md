# Proposal

## Why

Family roles are a hardcoded enum (`husband`, `wife`, `child`, `other`) with a fixed presentation order and a database CHECK constraint. Churches cannot add roles for their context (for example grandparents or guardians), and `GET /membership/families/{id}` sorts the roster in Java through `PersonMapper.ROSTER_ORDER` using the enum's `sortOrder`. Membership statuses already demonstrate the project pattern for church-configurable reference data (seeded defaults, per-church codes, resolved labels, tenant scoping, and typed conflict/validation errors) per ADR-0009, ADR-0012, ADR-0013, ADR-0018, ADR-0019, ADR-0020, ADR-0021, and ADR-0022; family roles should follow the same shape so churches can extend their roles and control presentation order.

## What Changes

- Add church-scoped `membership.family_roles` configuration mirroring `membership_statuses`: `code`, `label`, `sort_order`, `active`, audit columns, per-church case-insensitive code uniqueness, and the composite unique key needed for same-schema references.
- Add `GET /membership/family-roles`, `GET /membership/family-roles/{id}`, and `POST /membership/family-roles` (ADMIN) using the existing status capability conventions for validation, conflict mapping, 404 isolation, and audit fields.
- Seed four default roles per church — `husband` (0), `wife` (1), `child` (2), `other` (3) — on the existing `ChurchCreated` event and lazily before person role resolution, idempotently, so existing churches and new churches both have defaults.
- **BREAKING** Replace the `FamilyRole` enum and `FamilyRoleDto` enum with persisted per-church role codes. `Person.family_role` remains a lowercase code column (widened to 50), drops `chk_people_family_role`, and gains a composite foreign key `(church_id, family_role) -> family_roles(church_id, code)`.
- Validate `POST /membership/people` `familyRole` by resolving an active role for the caller's church and return HTTP 400 with a `familyRole` field error for unknown or inactive codes. Change `GET /membership/people` `familyRole` filter semantics from enum parsing (invalid value -> 400) to a plain code equality filter (unknown code -> empty page, matching `statusCode`).
- Add resolved `familyRoleLabel` to `PersonDto` and `PersonListItemDto` alongside `familyRole` (the code), loaded by the existing entity graphs and roster query.
- Order the family roster in SQL instead of Java: remove `PersonMapper.ROSTER_ORDER` and in-memory sorting; load the roster through a repository `Sort` on `familyRole.sortOrder`, last name, first name, and id, keeping the family detail request at a constant statement count.
- Add Flyway migration `membership/V4__create_family_roles_table.sql` that creates the table/indexes, backfills default roles for churches that already have people, widens `people.family_role`, drops the CHECK constraint, and adds the composite foreign key.

### Non-goals

- No update (`PATCH`), delete, rename, reorder, or activation endpoints yet; editing existing roles is deferred. The schema includes `label`, `sort_order`, and `active` so a future `PATCH` can be added without another schema rewrite (role codes remain immutable).
- No public family-role sort parameter or pagination on the roles listing; list ordering is fixed by `sortOrder`.
- No custom per-person role labels, no change to how membership statuses are configured, and no cross-church role sharing.
- No new cross-module event; the change consumes the existing `ChurchCreated` event.

## Capabilities

### New Capabilities

- `membership/family-roles`: Church-scoped family role configuration — create, list, and get roles; validation; per-church code uniqueness; default role seeding and idempotency; audit; schema and database constraints.

### Modified Capabilities

- `membership/families`: Family roster membership role values come from church-configured roles and roster ordering is defined by the role `sortOrder` then name/id in SQL.
- `membership/people`: Family role validation, filter behavior, person read model fields (`familyRole` code plus resolved `familyRoleLabel`), default role availability, and the person family-role column/constraint change.

## Impact

- **Modules:** `membership` only (new `.internal.roles` capability plus people/family read and write paths); consumes `organization.ChurchCreated` through the existing Modulith event registry (ADR-0012).
- **Database:** Flyway migration in the `membership` schema; new table, indexes, seeded/backfilled rows, altered `people.family_role`, dropped CHECK, and same-schema composite foreign key. No cross-schema foreign key (ADR-0009).
- **APIs:** New `/membership/family-roles` endpoints; breaking removal of the `familyRole` enum schema in person DTOs and of enum-validation 400 behavior for the people `familyRole` filter; additive `familyRoleLabel` on person responses. `GET /membership/families/{id}` roster order changes to SQL using configured role order and now resolves two statements instead of one.
- **Security:** All role endpoints are JWT-authenticated and church-scoped from `@OrganizationId`; cross-church role ids return 404 (ADR-0005). Role creation requires `ADMIN` (ADR-0006).
- **Tests/specs:** Update existing people/family integration, mapper, repository, validation, query-count, and OpenAPI tests; add family-role unit/integration/schema/seeding tests and update the `membership/families` and `membership/people` specs.
