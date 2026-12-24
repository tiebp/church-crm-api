# Spec Delta

## MODIFIED Requirements

### Requirement: Create family response
The system SHALL return HTTP 201 with the created family read model and a `Location` header of `/membership/families/{id}`. The read model SHALL contain an empty `people` array and the resolved `congregationId` for a newly created family.

#### Scenario: Response body and location
- **GIVEN** a successful family creation
- **WHEN** the response is returned
- **THEN** the body contains the server-generated `id`, the JWT `churchId`, the submitted fields, the resolved `congregationId`, non-null audit fields, and `people: []`, and the `Location` header is `/membership/families/{id}`

#### Scenario: Location resolves to the created family
- **GIVEN** a successful family creation
- **WHEN** the client follows the `Location` header with the same JWT
- **THEN** the system returns HTTP 200 with the same family read model

### Requirement: Family summary read model
Family list entries SHALL contain `id`, `churchId`, `name`, `address`, `weddingDate`, and `congregationId`. They SHALL NOT embed a roster or audit fields; omitting those fields from list entries SHALL NOT change audit recording.

#### Scenario: Summary omits roster and audit
- **GIVEN** a family with people
- **WHEN** the family appears in a search response
- **THEN** its entry contains no `people` roster and no `createdBy`, `createdAt`, `updatedBy`, or `updatedAt` fields

#### Scenario: Summary includes congregation id
- **GIVEN** a family assigned to congregation C
- **WHEN** the family appears in a search response
- **THEN** its entry contains `congregationId` with value C

### Requirement: Family endpoint surface
The system SHALL expose `POST /membership/families`, `GET /membership/families`, `GET /membership/families/{id}`, and `PATCH /membership/families/{id}` for families. Delete operations are not supported.

#### Scenario: OpenAPI exposes creation and detail
- **GIVEN** the generated OpenAPI document
- **WHEN** family paths are inspected
- **THEN** the POST, GET-by-id, and PATCH operations are documented and no delete operation is documented

#### Scenario: OpenAPI exposes search
- **GIVEN** the generated OpenAPI document
- **WHEN** family paths are inspected
- **THEN** the GET list operation is documented

### Requirement: Error contract
The system SHALL return RFC 9457 ProblemDetail errors per ADR-0013: HTTP 400 with `fieldErrors` for validation, HTTP 401 for a missing or invalid JWT, HTTP 404 for unknown or cross-church family or congregation references, HTTP 409 for duplicate names, and HTTP 500 with a generic message for unexpected failures.

#### Scenario: Validation error shape
- **GIVEN** a creation or update request that fails field validation
- **WHEN** the system rejects it
- **THEN** the response is HTTP 400 with a ProblemDetail containing `fieldErrors`

#### Scenario: Duplicate name error shape
- **GIVEN** a creation or update request that duplicates an existing family name in the church
- **WHEN** the system rejects it
- **THEN** the response is HTTP 409 with a ProblemDetail identifying `name`

#### Scenario: Missing or cross-church reference error shape
- **GIVEN** a family creation or update request referencing an unknown family or a congregation in another church
- **WHEN** the system rejects it
- **THEN** the response is HTTP 404 and never HTTP 403

#### Scenario: Unexpected failure
- **GIVEN** an unexpected server failure during family creation or update
- **WHEN** the system responds
- **THEN** the response is HTTP 500 with a generic ProblemDetail that exposes no internal details

## ADDED Requirements

### Requirement: Assign family congregation on creation
The system SHALL accept an optional `congregationId` on family creation. When omitted, the family SHALL be assigned to the church's main congregation. When provided, the congregation SHALL belong to the caller's church.

#### Scenario: Omitted congregation defaults to main congregation
- **GIVEN** church X has main congregation M and a user for church X submits a valid family creation request without `congregationId`
- **WHEN** the family is created
- **THEN** the response `congregationId` is M and the persisted family belongs to congregation M

#### Scenario: Provided congregation is assigned
- **GIVEN** church X has main congregation M and another congregation C, and a user for church X submits a valid family creation request with `congregationId` C
- **WHEN** the family is created
- **THEN** the response `congregationId` is C and the persisted family belongs to congregation C

#### Scenario: Unknown congregation is rejected
- **GIVEN** a user for church X submits a valid family creation request with a `congregationId` that does not exist
- **WHEN** the request is processed
- **THEN** the system returns HTTP 404 and no family is persisted

#### Scenario: Congregation in another church is rejected
- **GIVEN** church Y has congregation C and a user for church X submits a valid family creation request with `congregationId` C
- **WHEN** the request is processed
- **THEN** the system returns HTTP 404, never HTTP 403, and no family is persisted

### Requirement: Update family basic details
The system SHALL allow any authenticated user to update a family via `PATCH /membership/families/{id}`, scoped to the caller's church. `name` SHALL be required and `congregationId` SHALL be optional; an omitted or equal `congregationId` SHALL leave the current assignment unchanged, and a missing or invalid `name` SHALL return HTTP 400.

#### Scenario: Update family name
- **GIVEN** a family F in church X named `Doe` assigned to congregation M
- **WHEN** a user for church X calls `PATCH /membership/families/{id}` with a new valid `name` and no `congregationId`
- **THEN** the system returns HTTP 200 with the updated name, unchanged `congregationId` M, and unchanged roster

#### Scenario: Update family congregation
- **GIVEN** a family F in church X named `Doe` assigned to congregation M and another congregation C in church X
- **WHEN** a user for church X calls `PATCH /membership/families/{id}` with its current `name` and `congregationId` C
- **THEN** the system returns HTTP 200 with `congregationId` C, the name unchanged, and the roster unchanged

#### Scenario: Update both fields
- **GIVEN** a family F in church X
- **WHEN** a user for church X calls `PATCH /membership/families/{id}` with a new valid `name` and a valid `congregationId`
- **THEN** the system returns HTTP 200 with both updated values

#### Scenario: Omitted congregation remains unchanged
- **GIVEN** a family F in church X with a name and congregation
- **WHEN** a user for church X sends a patch containing only the required `name`
- **THEN** the omitted `congregationId` retains its previous value

#### Scenario: Matching congregation remains unchanged
- **GIVEN** a family F in church X named `Doe` assigned to congregation C
- **WHEN** a user for church X patches that family with `name` `Doe` and `congregationId` C
- **THEN** the system returns HTTP 200 with the family unchanged and updates no audit fields

#### Scenario: Missing name is rejected
- **GIVEN** a family F in church X
- **WHEN** a user for church X calls `PATCH /membership/families/{id}` with an empty object or only a `congregationId`
- **THEN** the system returns HTTP 400 with a field error for `name` and updates nothing

### Requirement: Family update validation
For PATCH, `name` SHALL be required, trimmed, and 3-200 characters, and SHALL remain case-insensitively unique within the church excluding the family itself. When `congregationId` is supplied and differs from the family's current congregation, it SHALL reference a congregation in the caller's church or return HTTP 404; an omitted or matching `congregationId` leaves the current assignment unchanged.

#### Scenario: Missing, null, empty, blank, or too-short name
- **GIVEN** a family F in church X
- **WHEN** a user sends a patch whose `name` is missing, null, empty, blank, or shorter than 3 characters after trimming
- **THEN** the system returns HTTP 400 with a field error for `name` and updates nothing

#### Scenario: Updated name too long
- **GIVEN** a family F in church X
- **WHEN** a user sends a patch whose `name` is longer than 200 characters
- **THEN** the system returns HTTP 400 with a field error for `name` and updates nothing

#### Scenario: Updated name is trimmed
- **GIVEN** a family F in church X
- **WHEN** a user sends a patch whose `name` has leading or trailing whitespace
- **THEN** the system returns HTTP 200 with the trimmed name

#### Scenario: Duplicate updated name
- **GIVEN** church X has families `Doe` and `Smith`
- **WHEN** a user updates `Smith` to `doe`
- **THEN** the system returns HTTP 409 with a conflict indicating `name` and updates nothing

#### Scenario: Keeping own name with different case
- **GIVEN** church X has a family named `Doe`
- **WHEN** a user patches that family's name to `DOE`
- **THEN** the system returns HTTP 200 with the updated casing

#### Scenario: Unknown congregation on update
- **GIVEN** a family F in church X
- **WHEN** a user patches F with its current `name` and a `congregationId` that does not exist
- **THEN** the system returns HTTP 404 and updates nothing

#### Scenario: Cross-church congregation on update
- **GIVEN** a family F in church X and a congregation C in church Y
- **WHEN** a user for church X patches F with its current `name` and `congregationId` C
- **THEN** the system returns HTTP 404, never HTTP 403, and updates nothing

### Requirement: Family update authorization and organization scope
`PATCH /membership/families/{id}` SHALL require a valid JWT but no specific role and SHALL scope the target family and congregation to the JWT church. Unauthenticated requests SHALL return HTTP 401; unknown or cross-church resources SHALL return HTTP 404.

#### Scenario: Unauthenticated update request
- **GIVEN** no valid JWT
- **WHEN** the client calls `PATCH /membership/families/{id}`
- **THEN** the system returns HTTP 401 and updates nothing

#### Scenario: Authenticated user without a church role
- **GIVEN** a valid JWT for church X carrying no church roles
- **WHEN** the client calls `PATCH /membership/families/{id}` with a valid patch
- **THEN** the system returns HTTP 200

#### Scenario: Nonexistent family
- **GIVEN** an authenticated user for church X and an id that does not exist
- **WHEN** the user calls `PATCH /membership/families/{id}`
- **THEN** the system returns HTTP 404 and updates nothing

#### Scenario: Family in another church
- **GIVEN** a family in church Y and an authenticated user for church X
- **WHEN** the user calls `PATCH /membership/families/{id}`
- **THEN** the system returns HTTP 404, never HTTP 403, and updates nothing

### Requirement: Family update audit
Updating a family SHALL preserve `createdBy` and `createdAt` and SHALL set `updatedBy` to the authenticated principal and `updatedAt` to a server-generated timestamp when at least one field changes. A valid no-op patch SHALL NOT modify audit fields.

#### Scenario: Audit fields on successful update
- **GIVEN** a family in church X created by user A and later updated by user B
- **WHEN** the update changes the name or congregation
- **THEN** `createdBy` and `createdAt` remain those of user A and the original creation, while `updatedBy` is user B and `updatedAt` is server-generated and not earlier than the previous value

#### Scenario: No-op patch preserves audit
- **GIVEN** a family in church X with existing audit values
- **WHEN** a user sends a valid patch containing the current name and current congregation
- **THEN** `createdBy`, `createdAt`, `updatedBy`, and `updatedAt` remain unchanged

### Requirement: Family update side effects
Updating family basic details SHALL persist only changes to the family's `name` and/or `congregationId`. It SHALL NOT create, update, or remove people, family memberships, or congregations.

#### Scenario: Roster unaffected by update
- **GIVEN** a family with existing people
- **WHEN** its name or congregation is updated
- **THEN** the family's people and their associations remain unchanged

#### Scenario: Update failure persists nothing
- **GIVEN** a patch that fails validation, uniqueness, or congregation lookup
- **WHEN** the request is rejected
- **THEN** the family row is unchanged

### Requirement: Family congregation schema migration
Flyway migration `membership/V5__add_family_congregation.sql` SHALL add a nullable `congregation_id UUID` column to `membership.families`, backfill existing families from their church's main congregation, set the column `NOT NULL`, and add an index, with no cross-schema foreign key per ADR-0009.

#### Scenario: Column and index created
- **GIVEN** a database migrated through membership migration V5
- **WHEN** the `membership.families` schema is inspected
- **THEN** `congregation_id` is a non-null UUID column, an index exists on it, and there is no cross-schema foreign key to `organization.congregations`

#### Scenario: Existing family is backfilled with main congregation
- **GIVEN** a family existing in `membership.families` before migration V5 whose church has a main congregation M
- **WHEN** migration V5 runs
- **THEN** the family's `congregation_id` is set to M

#### Scenario: Database rejects null congregation
- **GIVEN** the membership schema has migrated through V5
- **WHEN** a row is inserted directly with `congregation_id` null
- **THEN** the database rejects the insert
