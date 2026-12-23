# Membership Family Roles Specification

## Purpose

Defines church-scoped family role configuration: creating, listing, and retrieving roles, per-church code uniqueness, seeded defaults, audit fields, and tenant isolation.

## Requirements

### Requirement: Create family role
The system SHALL allow an authenticated church administrator to create a custom family role for the church identified by the JWT `organization_id` claim via `POST /membership/family-roles`.

#### Scenario: Successful creation
- **GIVEN** an `ADMIN` JWT whose `organization_id` is church X and a valid creation request
- **WHEN** the client calls `POST /membership/family-roles`
- **THEN** the system creates the role for church X and returns HTTP 201

### Requirement: Create family role authorization
The system SHALL require the `ADMIN` role to create a family role and SHALL return HTTP 401 for unauthenticated requests and HTTP 403 for authenticated users without `ADMIN`.

#### Scenario: Unauthenticated request
- **GIVEN** a creation request without a JWT
- **WHEN** the client calls `POST /membership/family-roles`
- **THEN** the system returns HTTP 401 and persists nothing

#### Scenario: Authenticated without ADMIN
- **GIVEN** a valid `USER` JWT
- **WHEN** the client calls `POST /membership/family-roles`
- **THEN** the system returns HTTP 403 and persists nothing

### Requirement: Create family role response
The system SHALL return HTTP 201 with the created role containing `id`, `churchId`, `code`, `label`, `sortOrder`, `active`, and audit fields. When omitted, `sortOrder` SHALL default to 0 and `active` SHALL be true. The response SHALL include a `Location` header of `/membership/family-roles/{id}`.

#### Scenario: Defaults applied
- **GIVEN** a valid creation request that omits `sortOrder`
- **WHEN** the role is created
- **THEN** the response is HTTP 201 with `sortOrder=0`, `active=true`, and non-null audit fields

#### Scenario: Location resolves to the created role
- **GIVEN** a successful role creation
- **WHEN** the client follows the `Location` header with the same JWT
- **THEN** the system returns HTTP 200 with the same family role

### Requirement: Create family role validation
The system SHALL validate creation input. `code` MUST be 1-50 characters matching `^[a-z][a-z0-9_]*$`; `label` MUST be 1-100 characters and not blank; `sortOrder` MUST be zero or greater. Invalid input SHALL return HTTP 400 with a field-level error.

#### Scenario: Invalid code
- **GIVEN** a creation request with an uppercase or malformed `code`
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `code`

#### Scenario: Invalid label
- **GIVEN** a creation request with a blank `label` or one longer than 100 characters
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `label`

#### Scenario: Invalid sort order
- **GIVEN** a creation request with a negative `sortOrder`
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `sortOrder`

### Requirement: Organization-scoped creation
The system SHALL assign every created family role to the church in the JWT `organization_id` claim and SHALL ignore any `churchId` supplied in the request body.

#### Scenario: Request churchId is ignored
- **GIVEN** an `ADMIN` JWT for church X and a request body containing `churchId` for church Y
- **WHEN** the role is created
- **THEN** the role belongs to church X and is not visible to church Y

### Requirement: Family role code uniqueness
The system SHALL enforce case-insensitive uniqueness of `code` within a church and SHALL return HTTP 409 with a conflict indicating `code` when a duplicate exists. The same code SHALL be allowed in another church.

#### Scenario: Duplicate code in the same church
- **GIVEN** church X already has a family role with code `husband`
- **WHEN** an administrator creates a role with code `Husband` or `husband` for church X
- **THEN** the system returns HTTP 409 with a conflict indicating `code`

#### Scenario: Same code in another church
- **GIVEN** church X has a family role with code `husband` and church Y does not
- **WHEN** an administrator for church Y creates a role with code `husband`
- **THEN** the system returns HTTP 201

#### Scenario: Database rejects a duplicate code
- **GIVEN** the `membership.family_roles` table exists and church X has a role with code `husband`
- **WHEN** a row with the same `church_id` and a case variant of `husband` is inserted directly
- **THEN** the database rejects the insert

### Requirement: List family roles
The system SHALL return all family roles for the caller's church, including inactive roles, ordered by `sortOrder` ascending. Any authenticated user in the church SHALL be able to list roles.

#### Scenario: Ordered list
- **GIVEN** church X has roles with `sortOrder` 30, 0, and 10
- **WHEN** an authenticated user for church X calls `GET /membership/family-roles`
- **THEN** the system returns HTTP 200 with the roles ordered 0, 10, 30

#### Scenario: Inactive roles included
- **GIVEN** church X has an inactive family role
- **WHEN** an authenticated user for church X lists roles
- **THEN** the inactive role is included in the response

#### Scenario: Church isolation
- **GIVEN** church Y has a family role and an authenticated user for church X
- **WHEN** the user calls `GET /membership/family-roles`
- **THEN** no church Y role appears in the response

#### Scenario: Unauthenticated request
- **GIVEN** no valid JWT
- **WHEN** the user calls `GET /membership/family-roles`
- **THEN** the system returns HTTP 401

### Requirement: Get family role by id
The system SHALL return a single family role by id when it belongs to the caller's church and SHALL return HTTP 404 when it does not exist or belongs to another church. Any authenticated user in the church SHALL be able to read a role.

#### Scenario: Role found
- **GIVEN** a family role in church X and an authenticated user for church X
- **WHEN** the user calls `GET /membership/family-roles/{id}`
- **THEN** the system returns HTTP 200 with the role

#### Scenario: Nonexistent role
- **GIVEN** an authenticated user for church X and an id that does not exist
- **WHEN** the user calls `GET /membership/family-roles/{id}`
- **THEN** the system returns HTTP 404

#### Scenario: Role in another church
- **GIVEN** a family role in church Y and an authenticated user for church X
- **WHEN** the user calls `GET /membership/family-roles/{id}`
- **THEN** the system returns HTTP 404, never HTTP 403, and discloses no role data

#### Scenario: Unauthenticated request
- **GIVEN** no valid JWT
- **WHEN** the user calls `GET /membership/family-roles/{id}`
- **THEN** the system returns HTTP 401

### Requirement: Default family role seeding
When a church is created, the system SHALL asynchronously seed four active default family roles for that church: `husband` (sortOrder 0, label Husband), `wife` (sortOrder 1, label Wife), `child` (sortOrder 2, label Child), and `other` (sortOrder 3, label Other).

#### Scenario: Defaults created after church creation
- **GIVEN** a successful `ChurchCreated` event
- **WHEN** the event is processed
- **THEN** the church has the four default family roles with the specified codes, labels, and sort orders

### Requirement: Family role seeding idempotency
The default family role seeding SHALL be idempotent so that duplicate event deliveries or retries do not create duplicates or fail.

#### Scenario: Duplicate delivery
- **GIVEN** the defaults for a church have already been seeded
- **WHEN** the church creation event is delivered again
- **THEN** the church still has exactly four default family roles and no error is raised

### Requirement: Family role audit
The system SHALL record `createdBy`, `createdAt`, `updatedBy`, and `updatedAt` for every family role. User-created roles SHALL use the authenticated administrator as the actor; seeded defaults SHALL use `system`.

#### Scenario: Seeded role audit
- **GIVEN** a seeded default family role
- **WHEN** it is read
- **THEN** `createdBy` and `updatedBy` are `system`, and `createdAt` and `updatedAt` are set

#### Scenario: User-created role audit
- **GIVEN** a family role created by an authenticated administrator
- **WHEN** it is read
- **THEN** `createdBy` is the administrator, and `createdAt` and `updatedAt` are set

### Requirement: Family role schema migration
The system SHALL add `membership.family_roles` and link people to it in Flyway migration `membership/V4__create_family_roles_table.sql`: table with audit columns, unique `(church_id, lower(code))`, unique `(church_id, code)`, index `(church_id, sort_order)`; backfill default roles; widen `people.family_role` to 50; drop `chk_people_family_role`; add FK to `family_roles(church_id, code)`. No cross-schema FK.

#### Scenario: Migration creates table and constraints
- **GIVEN** a database without the `membership.family_roles` table
- **WHEN** Flyway runs the family roles migration
- **THEN** the table, audit columns, both unique indexes, and the listing index exist, and `church_id` has no cross-schema foreign key

#### Scenario: Existing people remain valid
- **GIVEN** a church with people stored before the migration
- **WHEN** Flyway runs the family roles migration
- **THEN** the four default roles are backfilled for that church, the people keep their role codes, and the foreign key is added successfully

#### Scenario: Database rejects an unconfigured role
- **GIVEN** the `membership.people` table has its family role foreign key
- **WHEN** a person row is inserted with a `family_role` code not configured for that church
- **THEN** the database rejects the insert
