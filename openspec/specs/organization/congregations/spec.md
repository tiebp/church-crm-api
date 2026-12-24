# Congregations Specification

## Purpose

Defines church-scoped congregation management so authenticated users can list and inspect congregations, and church administrators can add non-main congregations for their own church.

## Requirements

### Requirement: Create congregation
The system SHALL allow a church ADMIN to create a congregation for the church identified by the JWT `organization_id` claim via `POST /churches/congregation`.

#### Scenario: Successful creation with required fields only
- **GIVEN** a valid JWT for church X with the ADMIN role and a request body containing only a valid `name`
- **WHEN** the client calls `POST /churches/congregation`
- **THEN** the system creates a congregation for church X and returns HTTP 201

#### Scenario: Successful creation with address
- **GIVEN** a valid JWT for church X with the ADMIN role and a request with a valid `name` and complete `address`
- **WHEN** the client calls `POST /churches/congregation`
- **THEN** the system returns HTTP 201 with the stored address returned unchanged

#### Scenario: Omitted address remains null
- **GIVEN** a valid JWT for church X with the ADMIN role and a request with no `address`
- **WHEN** the client calls `POST /churches/congregation`
- **THEN** the system returns HTTP 201 and the response `address` is null

### Requirement: Create congregation response
The system SHALL return HTTP 201 with the created congregation detail read model and a `Location` header of `/churches/congregation/{id}`. New congregations SHALL be non-main and SHALL return the JWT `churchId`, the trimmed `name`, `isMain: false`, the stored `address`, and non-null audit fields.

#### Scenario: Response body and location
- **GIVEN** a successful congregation creation
- **WHEN** the response is returned
- **THEN** the body contains the server-generated `id`, the JWT `churchId`, the trimmed `name`, `isMain: false`, `address`, and audit fields, and the `Location` header is `/churches/congregation/{id}`

#### Scenario: Location resolves to the created congregation
- **GIVEN** a successful congregation creation
- **WHEN** the client follows the `Location` header with the same JWT
- **THEN** the system returns HTTP 200 with the same congregation detail read model

### Requirement: Congregation creation authorization
`POST /churches/congregation` SHALL require a valid JWT and the `ADMIN` role. Requests without a valid JWT SHALL return HTTP 401; authenticated non-ADMIN requests SHALL return HTTP 403; rejected requests SHALL persist nothing.

#### Scenario: Unauthenticated request
- **GIVEN** a creation request without a valid JWT
- **WHEN** the client calls `POST /churches/congregation`
- **THEN** the system returns HTTP 401 and no congregation is persisted

#### Scenario: Authenticated non-admin user
- **GIVEN** a valid JWT for church X without the ADMIN role
- **WHEN** the client calls `POST /churches/congregation` with a valid request
- **THEN** the system returns HTTP 403 and no congregation is persisted

#### Scenario: Authenticated admin user
- **GIVEN** a valid JWT for church X with the ADMIN role and a valid request
- **WHEN** the client calls `POST /churches/congregation`
- **THEN** the system returns HTTP 201

### Requirement: Organization-scoped congregation creation
The system SHALL derive `churchId` only from the JWT `organization_id` claim, SHALL ignore any `churchId` or `isMain` supplied in the request body, and SHALL NOT create or modify a congregation for another church.

#### Scenario: Request churchId and isMain are ignored
- **GIVEN** a JWT for church X with the ADMIN role and a request body containing `churchId` for church Y and `isMain: true`
- **WHEN** the congregation is created
- **THEN** the response `churchId` is church X, `isMain` is false, and no church Y congregation is created or modified

### Requirement: Congregation name validation
The system SHALL require a non-blank congregation `name` of 3-200 characters after trimming leading and trailing whitespace, and SHALL return HTTP 400 with a field-level error for `name` otherwise.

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
- **WHEN** the congregation is created
- **THEN** the response `name` contains the trimmed value

### Requirement: Congregation address validation
The system SHALL accept `address` as optional. When present, address `line1` (3-200) and `city` (3-100) SHALL be required; `line2` (3-200) and `postalCode` (3-20) SHALL be optional and MAY be null or empty.

#### Scenario: Complete valid address
- **GIVEN** a creation request with `line1`, `line2`, `city`, and `postalCode` all within their limits
- **WHEN** the congregation is created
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
- **WHEN** the congregation is created
- **THEN** the system returns HTTP 201 and stores the optional fields as null

### Requirement: Congregation audit
The system SHALL record `createdBy`, `createdAt`, `updatedBy`, and `updatedAt` for every congregation. `createdBy` and `updatedBy` SHALL be the authenticated principal, and the timestamps SHALL be server-generated.

#### Scenario: Audit fields populated
- **GIVEN** a congregation created by an authenticated ADMIN user
- **WHEN** the creation response is returned
- **THEN** `createdBy` and `updatedBy` identify that user and `createdAt` and `updatedAt` are set

### Requirement: List congregations
The system SHALL allow any authenticated user to list congregations in the JWT church via `GET /churches/congregation`, returning an unpaged JSON array ordered by main congregation first, then `name` ascending, then `id` ascending.

#### Scenario: Authenticated user lists churches congregations
- **GIVEN** an authenticated user for church X and congregations in church X
- **WHEN** the client calls `GET /churches/congregation`
- **THEN** the system returns HTTP 200 with only church X congregations, ordered main-first then by `name` ascending and `id` ascending

#### Scenario: Main congregation appears first
- **GIVEN** church X has a main congregation and additional congregations
- **WHEN** the client calls `GET /churches/congregation`
- **THEN** the main congregation is the first entry regardless of its name

#### Scenario: Same name tie-breaker
- **GIVEN** church X has two non-main congregations with the same name
- **WHEN** the client calls `GET /churches/congregation`
- **THEN** the system orders the two entries by `id` ascending

#### Scenario: Unauthenticated list request
- **GIVEN** no valid JWT
- **WHEN** the client calls `GET /churches/congregation`
- **THEN** the system returns HTTP 401

### Requirement: Congregation summary read model
List entries from `GET /churches/congregation` SHALL contain `id`, `churchId`, `name`, `isMain`, and `address`. They SHALL NOT include audit fields; omitting those fields from list entries SHALL NOT change audit recording.

#### Scenario: Summary omits audit
- **GIVEN** a church with congregations
- **WHEN** the client calls `GET /churches/congregation`
- **THEN** each entry contains `id`, `churchId`, `name`, `isMain`, and `address` and contains no `createdBy`, `createdAt`, `updatedBy`, or `updatedAt` fields

### Requirement: Church isolation for congregation list
The system SHALL return only congregations belonging to the JWT church on `GET /churches/congregation`; congregations of other churches SHALL never appear.

#### Scenario: Other church congregations excluded
- **GIVEN** church X has only its main congregation and church Y has additional congregations
- **WHEN** an authenticated user for church X calls `GET /churches/congregation`
- **THEN** the response contains only church X's main congregation and no church Y congregation

### Requirement: Get congregation by ID
The system SHALL allow any authenticated user to retrieve one congregation by id via `GET /churches/congregation/{id}`, scoped to the church in the JWT `organization_id` claim.

#### Scenario: Congregation found
- **GIVEN** a congregation in church X and an authenticated user for church X
- **WHEN** the user calls `GET /churches/congregation/{id}`
- **THEN** the system returns HTTP 200 with the congregation detail read model including audit fields

#### Scenario: Unauthenticated request
- **GIVEN** no valid JWT
- **WHEN** the user calls `GET /churches/congregation/{id}`
- **THEN** the system returns HTTP 401 and discloses no congregation data

#### Scenario: Nonexistent congregation
- **GIVEN** an authenticated user for church X and an id that does not exist
- **WHEN** the user calls `GET /churches/congregation/{id}`
- **THEN** the system returns HTTP 404

#### Scenario: Congregation in another church
- **GIVEN** a congregation in church Y and an authenticated user for church X
- **WHEN** the user calls `GET /churches/congregation/{id}`
- **THEN** the system returns HTTP 404, never HTTP 403, and discloses no congregation data

### Requirement: Congregation database constraints
The system SHALL store congregations in the existing `organization.congregations` schema and SHALL rely on the existing partial unique index enforcing at most one main congregation per church. No new organization migration or cross-schema foreign key is required per ADR-0009.

#### Scenario: Database rejects a second main congregation
- **GIVEN** church X already has a main congregation
- **WHEN** a row with the same `church_id` and `is_main = true` is inserted directly
- **THEN** the database rejects the insert

#### Scenario: Main congregation remains unchanged by creation
- **GIVEN** church X has a main congregation
- **WHEN** an ADMIN creates a new congregation for church X
- **THEN** the existing main congregation remains the only main congregation

### Requirement: Congregation error contract
The system SHALL return RFC 9457 ProblemDetail errors per ADR-0013: HTTP 400 with `fieldErrors` for validation, HTTP 401 for a missing or invalid JWT, HTTP 403 for an authenticated non-ADMIN creation request, HTTP 404 for unknown or cross-church congregation ids, and HTTP 500 with a generic message for unexpected failures.

#### Scenario: Validation error shape
- **GIVEN** a creation request that fails field validation
- **WHEN** the system rejects it
- **THEN** the response is HTTP 400 with a ProblemDetail containing `fieldErrors`

#### Scenario: Cross-church error shape
- **GIVEN** an authenticated user for church X requesting a congregation in church Y
- **WHEN** the system rejects the request
- **THEN** the response is HTTP 404 and never HTTP 403

#### Scenario: Unexpected failure
- **GIVEN** an unexpected server failure during congregation processing
- **WHEN** the system responds
- **THEN** the response is HTTP 500 with a generic ProblemDetail that exposes no internal details

### Requirement: Congregation endpoint surface
The system SHALL expose `POST /churches/congregation`, `GET /churches/congregation`, and `GET /churches/congregation/{id}`. Update and delete operations for congregations SHALL NOT be supported.

#### Scenario: OpenAPI exposes congregation operations
- **GIVEN** the generated OpenAPI document
- **WHEN** congregation paths are inspected
- **THEN** the POST, GET list, and GET-by-id operations are documented with bearer JWT security and no update or delete operation is documented
