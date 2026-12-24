# Membership Families Specification

## Purpose

Defines how authenticated church users create family records in their own church, including optional address and wedding date, validation, per-church name uniqueness, tenant scoping, and audit fields.

## Requirements

### Requirement: Create family
The system SHALL allow any authenticated user to create a family for the church identified by the JWT `organization_id` claim via `POST /membership/families`.

#### Scenario: Successful creation with required fields only
- **GIVEN** a valid JWT whose `organization_id` is church X and a request body containing only a valid `name`
- **WHEN** the client calls `POST /membership/families`
- **THEN** the system creates the family for church X and returns HTTP 201

#### Scenario: Successful creation with full address and wedding date
- **GIVEN** a valid JWT for church X and a request with a valid `name`, a complete `address`, and an ISO-8601 `weddingDate`
- **WHEN** the client calls `POST /membership/families`
- **THEN** the system returns HTTP 201 with the address and wedding date stored and returned unchanged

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

### Requirement: Create family authorization
The system SHALL require a valid JWT but no specific role. Requests without a valid JWT SHALL return HTTP 401 and SHALL persist nothing.

#### Scenario: Unauthenticated request
- **GIVEN** a creation request without a JWT
- **WHEN** the client calls `POST /membership/families`
- **THEN** the system returns HTTP 401 and no family is persisted

#### Scenario: Authenticated user without a church role
- **GIVEN** a valid JWT for church X that carries no church roles
- **WHEN** the client calls `POST /membership/families` with a valid request
- **THEN** the system returns HTTP 201

### Requirement: Organization-scoped creation
The system SHALL derive `churchId` only from the JWT `organization_id` claim, SHALL ignore any `churchId` supplied in the request body, and SHALL NOT create a family for another church.

#### Scenario: Request churchId is ignored
- **GIVEN** a JWT for church X and a request body containing `churchId` for church Y
- **WHEN** the family is created
- **THEN** the response `churchId` is church X and the family belongs to church X

### Requirement: Family name validation
The system SHALL require a non-blank `name` of 3-200 characters after trimming leading and trailing whitespace, and SHALL return HTTP 400 with a field-level error for `name` otherwise.

#### Scenario: Name too short after trimming
- **GIVEN** a creation request whose `name` is shorter than 3 characters after trimming
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `name`

#### Scenario: Name too long
- **GIVEN** a creation request whose `name` is longer than 200 characters
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `name`

#### Scenario: Blank name
- **GIVEN** a creation request whose `name` is null, empty, or whitespace only
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `name`

#### Scenario: Name is trimmed
- **GIVEN** a creation request whose `name` has leading or trailing whitespace
- **WHEN** the family is created
- **THEN** the response `name` contains the trimmed value

### Requirement: Family name uniqueness
The system SHALL enforce case-insensitive uniqueness of `name` within a church and SHALL return HTTP 409 when a duplicate exists. The same name SHALL be allowed in another church.

#### Scenario: Duplicate name in the same church
- **GIVEN** church X already has a family named `Doe`
- **WHEN** a user for church X creates a family named `doe`
- **THEN** the system returns HTTP 409 with a conflict indicating `name`

#### Scenario: Same name in another church
- **GIVEN** church X has a family named `Doe` and church Y does not
- **WHEN** a user for church Y creates a family named `Doe`
- **THEN** the system returns HTTP 201

#### Scenario: Database rejects a duplicate name
- **GIVEN** the `membership.families` table exists and church X has a family named `Doe`
- **WHEN** a row with the same `church_id` and a case variant of `Doe` is inserted directly
- **THEN** the database rejects the insert

### Requirement: Address validation
The system SHALL accept `address` as optional. When present, `line1` (3-200) and `city` (3-100) SHALL be required; `line2` (3-200), `state` (3-100), `country` (3-60), and `postalCode` (3-20) SHALL be optional and MAY be null or empty.

#### Scenario: Address omitted
- **GIVEN** a creation request with no `address`
- **WHEN** the family is created
- **THEN** the system returns HTTP 201 and the response `address` is null

#### Scenario: Complete valid address
- **GIVEN** a creation request with `line1`, `line2`, `city`, `state`, `country`, and `postalCode` all within their limits
- **WHEN** the family is created
- **THEN** the system returns HTTP 201 and the response contains every supplied address field

#### Scenario: Missing line1
- **GIVEN** a creation request with an `address` that has no `line1`
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `address.line1`

#### Scenario: Missing city
- **GIVEN** a creation request with an `address` that has no `city`
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `address.city`

#### Scenario: Optional address field too short
- **GIVEN** a creation request with a supplied optional address field shorter than its minimum length
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for that address field

#### Scenario: Empty optional address fields
- **GIVEN** a creation request whose optional address fields are empty strings
- **WHEN** the family is created
- **THEN** the system returns HTTP 201 and stores the empty optional fields as null

### Requirement: Wedding date validation
The system SHALL accept `weddingDate` as an optional ISO-8601 `YYYY-MM-DD` date, SHALL store null when it is omitted, and SHALL return HTTP 400 for malformed values.

#### Scenario: Wedding date omitted
- **GIVEN** a creation request with no `weddingDate`
- **WHEN** the family is created
- **THEN** the system returns HTTP 201 and the response `weddingDate` is null

#### Scenario: Valid wedding date
- **GIVEN** a creation request with `weddingDate` set to a valid `YYYY-MM-DD` date
- **WHEN** the family is created
- **THEN** the system returns HTTP 201 and the response contains that date

#### Scenario: Malformed wedding date
- **GIVEN** a creation request with a `weddingDate` that is not a valid ISO-8601 date
- **WHEN** the request is processed
- **THEN** the system returns HTTP 400

### Requirement: Family audit
The system SHALL record `createdBy`, `createdAt`, `updatedBy`, and `updatedAt` for every family. `createdBy` and `updatedBy` SHALL be the authenticated principal, and the timestamps SHALL be server-generated.

#### Scenario: Audit fields populated
- **GIVEN** a family created by an authenticated user
- **WHEN** the creation response is returned
- **THEN** `createdBy` and `updatedBy` identify that user and `createdAt` and `updatedAt` are set

### Requirement: Atomic creation and no side effects
The system SHALL persist only the family row atomically. Creating a family SHALL NOT create, link, or modify any person, and a family MAY exist with no people.

#### Scenario: No person is created
- **GIVEN** a valid family creation request
- **WHEN** the family is created
- **THEN** only the family is persisted and no person is created or linked

#### Scenario: Validation failure persists nothing
- **GIVEN** a family creation request that fails validation or name uniqueness
- **WHEN** the request is rejected
- **THEN** no family row is persisted

### Requirement: Family schema migration
The system SHALL create the `membership.families` table in Flyway migration `membership/V2__create_families_table.sql` with audit columns, a `church_id` index, a unique index on `(church_id, lower(name))`, and no cross-schema foreign key per ADR-0009.

#### Scenario: Migration creates table and indexes
- **GIVEN** a database without the `membership.families` table
- **WHEN** Flyway runs the family migration
- **THEN** the table, address and wedding-date columns, audit columns, `church_id` index, and unique name index exist

#### Scenario: No cross-schema foreign key
- **GIVEN** the family migration has run
- **WHEN** the schema is inspected
- **THEN** `church_id` is indexed and has no cross-schema foreign key to `organization.churches`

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

### Requirement: Get family by ID
The system SHALL allow any authenticated user to retrieve one family by id via `GET /membership/families/{id}`, scoped to the church in the JWT `organization_id` claim.

#### Scenario: Family found
- **GIVEN** a family in church X and an authenticated user for church X
- **WHEN** the user calls `GET /membership/families/{id}`
- **THEN** the system returns HTTP 200 with the family read model and its roster

#### Scenario: Unauthenticated request
- **GIVEN** no valid JWT
- **WHEN** the user calls `GET /membership/families/{id}`
- **THEN** the system returns HTTP 401 and discloses no family data

#### Scenario: Nonexistent family
- **GIVEN** an authenticated user for church X and an id that does not exist
- **WHEN** the user calls `GET /membership/families/{id}`
- **THEN** the system returns HTTP 404

#### Scenario: Family in another church
- **GIVEN** a family in church Y and an authenticated user for church X
- **WHEN** the user calls `GET /membership/families/{id}`
- **THEN** the system returns HTTP 404, never HTTP 403, and discloses no family or person data

### Requirement: Family roster
The family read model SHALL embed the family's people in a `people` array ordered by each person's church-configured family role `sortOrder`, then last name, first name, and id. Each entry SHALL include the family role code, the resolved family role label, the resolved `familyName`, and the current membership status label, including inactive statuses and inactive roles.

#### Scenario: Empty roster
- **GIVEN** a family with no people
- **WHEN** the family is read
- **THEN** the response contains `people: []`

#### Scenario: Roster order
- **GIVEN** a family with people in several roles configured with ascending sort orders
- **WHEN** the family is read
- **THEN** `people` lists the members in ascending role `sortOrder`, with last name, first name, and id as tie-breakers

#### Scenario: Configured role order controls the roster
- **GIVEN** a church configures a custom family role with a lower `sortOrder` than an existing role and a family has people in both
- **WHEN** the family is read
- **THEN** the person in the lower-`sortOrder` role appears first, regardless of creation order

#### Scenario: Inactive status label is resolved
- **GIVEN** a family member whose membership status is inactive
- **WHEN** the family is read
- **THEN** that person's `membershipInfo.statusLabel` contains the current label for the status code

#### Scenario: Inactive role label is resolved
- **GIVEN** a family member whose family role is inactive
- **WHEN** the family is read
- **THEN** that person's `familyRoleLabel` contains the current configured label

#### Scenario: New person appears in roster
- **GIVEN** a family with an existing roster
- **WHEN** a person is created in that family
- **THEN** a subsequent family read includes the new person

### Requirement: Search families
The system SHALL allow any authenticated user to search families in the JWT church via `GET /membership/families`, returning a paged `PageResponse` of family summary read models. Queries SHALL be church-scoped. Requests use one-based `page` and `pageSize` parameters. The default page size SHALL be 20, the maximum SHALL be 100, and the allowed sort field SHALL be `name`.

#### Scenario: Name search
- **GIVEN** church X has families named `Doe` and `Smith`
- **WHEN** the user searches with `name=do`
- **THEN** the response contains `Doe` and not `Smith`, using a case-insensitive contains match

#### Scenario: No matches
- **GIVEN** no family in church X matches the query
- **WHEN** the user searches
- **THEN** the response contains an empty `content` array and `totalElements` 0

#### Scenario: Church isolation
- **GIVEN** church Y has a family matching the query
- **WHEN** an authenticated user for church X searches
- **THEN** no church Y family appears in `content` or the total counts

#### Scenario: Unauthenticated request
- **GIVEN** no valid JWT
- **WHEN** the user calls `GET /membership/families`
- **THEN** the system returns HTTP 401

#### Scenario: Out-of-range paging
- **GIVEN** an authenticated user for church X
- **WHEN** the user supplies a page below 1 or a `pageSize` above 100
- **THEN** the system returns HTTP 200 with the page normalized to page 1 or `pageSize` normalized to the maximum size

#### Scenario: Invalid sort
- **GIVEN** an authenticated user for church X
- **WHEN** the user supplies an unsupported sort field or direction
- **THEN** the system returns HTTP 400 with a ProblemDetail and `allowedFields` containing `name`

### Requirement: Order family search results
The system SHALL order family search results by `updatedAt` ascending by default. When the user supplies a `name` sort, the system SHALL apply it first and append `updatedAt` ascending as the final tie-breaker.

#### Scenario: Default ordering
- **GIVEN** church X has families with different update times and no sort is supplied
- **WHEN** an authenticated user for church X calls `GET /membership/families`
- **THEN** the system returns HTTP 200 with families ordered by `updatedAt` ascending

#### Scenario: Name sort with update tie-break
- **GIVEN** church X has families with duplicate and distinct names
- **WHEN** the user supplies `sort=name,desc`
- **THEN** the response orders families by name descending, with `updatedAt` ascending as the final tie-breaker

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

### Requirement: Paged family response
Family search responses SHALL use a stable page envelope with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

#### Scenario: Envelope metadata
- **GIVEN** church X has 25 families and the user requests page 1 with pageSize 10
- **WHEN** the search response is returned
- **THEN** `content` contains 10 entries, `page` is 0, `size` is 10, `totalElements` is 25, `totalPages` is 3, `first` is true, and `last` is false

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
