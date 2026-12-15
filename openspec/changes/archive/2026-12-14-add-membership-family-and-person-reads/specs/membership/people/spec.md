# Spec Delta

## ADDED Requirements

### Requirement: Get person by ID
The system SHALL allow any authenticated user to retrieve one person by id via `GET /membership/people/{id}`, scoped to the church in the JWT `organization_id` claim.

#### Scenario: Person found
- **GIVEN** a person in church X and an authenticated user for church X
- **WHEN** the user calls `GET /membership/people/{id}`
- **THEN** the system returns HTTP 200 with the person read model

#### Scenario: Resolved family name and status label
- **GIVEN** a person in a family with a configured membership status
- **WHEN** the person is read
- **THEN** the response contains the family's current `familyName`, the stored `membershipInfo.statusCode`, and the current status label, including when the status is inactive

#### Scenario: Unauthenticated request
- **GIVEN** no valid JWT
- **WHEN** the user calls `GET /membership/people/{id}`
- **THEN** the system returns HTTP 401 and discloses no person data

#### Scenario: Nonexistent person
- **GIVEN** an authenticated user for church X and an id that does not exist
- **WHEN** the user calls `GET /membership/people/{id}`
- **THEN** the system returns HTTP 404

#### Scenario: Person in another church
- **GIVEN** a person in church Y and an authenticated user for church X
- **WHEN** the user calls `GET /membership/people/{id}`
- **THEN** the system returns HTTP 404, never HTTP 403, and discloses no person or family data

### Requirement: Person endpoint surface
The system SHALL expose `POST /membership/people` and `GET /membership/people/{id}` for people. Update and delete operations are not supported.

#### Scenario: OpenAPI exposes creation and detail
- **GIVEN** the generated OpenAPI document
- **WHEN** person paths are inspected
- **THEN** the flat POST and GET-by-id operations are documented and no update or delete operation is documented

## MODIFIED Requirements

### Requirement: Create a person in an existing family

The system SHALL allow any authenticated user to create one person in an existing family belonging to the church identified by the JWT `organization_id` claim via `POST /membership/people`, with the family identified by `familyId` in the request body.

#### Scenario: Successful creation

- **GIVEN** a valid JWT for church X and an existing family in church X
- **WHEN** the client submits a valid person creation request with that family's `familyId`
- **THEN** the system creates the person in that family and returns HTTP 201

#### Scenario: Unauthenticated request

- **GIVEN** no valid JWT
- **WHEN** the client submits a person creation request
- **THEN** the system returns HTTP 401 and persists nothing

#### Scenario: No role requirement

- **GIVEN** a valid JWT for church X with no church roles
- **WHEN** the client submits a valid person creation request for a family in church X
- **THEN** the system returns HTTP 201

### Requirement: Create person response

The system SHALL return HTTP 201 with the created person read model and a `Location` header of `/membership/people/{id}`.

#### Scenario: Response body and location

- **GIVEN** a successful person creation
- **WHEN** the response is returned
- **THEN** the body contains the server-generated `id`, the JWT `churchId`, the submitted `familyId`, the family's `familyName`, the submitted fields, and non-null audit fields, and the `Location` header is `/membership/people/{id}`

#### Scenario: Status label in response

- **GIVEN** a successful person creation using an active status
- **WHEN** the response is returned
- **THEN** `membershipInfo.statusCode` contains the submitted code and `membershipInfo.statusLabel` contains that status's configured label

#### Scenario: Location resolves to the created person

- **GIVEN** a successful person creation
- **WHEN** the client follows the `Location` header with the same JWT
- **THEN** the system returns HTTP 200 with the same person read model

### Requirement: Church-scoped family resolution

The system SHALL resolve `familyId` only within the caller's church during person creation and SHALL return HTTP 404, never HTTP 403, when the family is absent or belongs to another church.

#### Scenario: Missing familyId in request body

- **GIVEN** a person creation request without a `familyId`
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `familyId` and creates nothing

#### Scenario: Missing family path identifier

- **GIVEN** a request to the former nested person creation path without a `familyId` segment
- **WHEN** the request is routed
- **THEN** the system returns HTTP 404 and creates nothing

#### Scenario: Nonexistent family

- **GIVEN** a valid JWT for church X and a well-formed `familyId` that does not exist in church X
- **WHEN** the client submits a person creation request
- **THEN** the system returns HTTP 404 and creates no person and no family

#### Scenario: Family in another church

- **GIVEN** a valid JWT for church X and a family that belongs to church Y
- **WHEN** the client submits a person creation request using that family's id
- **THEN** the system returns HTTP 404, discloses no family data, and creates no person

## REMOVED Requirements

### Requirement: Only person creation endpoint
**Reason**: Person detail read is now part of the capability and creation moves to a flat route; the old requirement forbade both.
**Migration**: Use `POST /membership/people` for creation and `GET /membership/people/{id}` for detail. List, update, and delete remain out of scope for this change.
