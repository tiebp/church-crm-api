# Spec Delta

## ADDED Requirements

### Requirement: Family endpoint surface
The system SHALL expose `POST /membership/families` and `GET /membership/families/{id}` for families. Update and delete operations are not supported.

#### Scenario: OpenAPI exposes creation and detail
- **GIVEN** the generated OpenAPI document
- **WHEN** family paths are inspected
- **THEN** the POST and GET-by-id operations are documented and no update or delete operation is documented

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
The family read model SHALL embed the family's people in a `people` array ordered by family role (`husband`, `wife`, `child`, `other`), then last name, first name, and id. Each entry SHALL include the resolved `familyName` and the current membership status label, including inactive statuses.

#### Scenario: Empty roster
- **GIVEN** a family with no people
- **WHEN** the family is read
- **THEN** the response contains `people: []`

#### Scenario: Roster order
- **GIVEN** a family with people in several roles
- **WHEN** the family is read
- **THEN** `people` lists husband, wife, child, and other members in that role order, with last name, first name, and id as tie-breakers

#### Scenario: Inactive status label is resolved
- **GIVEN** a family member whose membership status is inactive
- **WHEN** the family is read
- **THEN** that person's `membershipInfo.statusLabel` contains the current label for the status code

#### Scenario: New person appears in roster
- **GIVEN** a family with an existing roster
- **WHEN** a person is created in that family
- **THEN** a subsequent family read includes the new person

## MODIFIED Requirements

### Requirement: Create family response
The system SHALL return HTTP 201 with the created family read model and a `Location` header of `/membership/families/{id}`. The read model SHALL contain an empty `people` array for a newly created family.

#### Scenario: Response body and location
- **GIVEN** a successful family creation
- **WHEN** the response is returned
- **THEN** the body contains the server-generated `id`, the JWT `churchId`, the submitted fields, non-null audit fields, and `people: []`, and the `Location` header is `/membership/families/{id}`

#### Scenario: Location resolves to the created family
- **GIVEN** a successful family creation
- **WHEN** the client follows the `Location` header with the same JWT
- **THEN** the system returns HTTP 200 with the same family read model

## REMOVED Requirements

### Requirement: Only family creation endpoint
**Reason**: The capability now includes a church-scoped family detail read with a roster.
**Migration**: Use `GET /membership/families/{id}` for family detail. List, update, and delete remain out of scope for this change.
