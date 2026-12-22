# Spec Delta

## MODIFIED Requirements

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

#### Scenario: Family role label in response

- **GIVEN** a successful person creation using an active family role
- **WHEN** the response is returned
- **THEN** `familyRole` contains the submitted role code and `familyRoleLabel` contains that role's configured label

#### Scenario: Location resolves to the created person

- **GIVEN** a successful person creation
- **WHEN** the client follows the `Location` header with the same JWT
- **THEN** the system returns HTTP 200 with the same person read model

### Requirement: Family role validation

The system SHALL require `familyRole` to match the code of an active family role configured for the caller's church, and SHALL reject unknown or inactive codes with a field-level HTTP 400 for `familyRole`.

#### Scenario: Valid family role

- **GIVEN** a request whose `familyRole` is `wife`
- **WHEN** the person is created
- **THEN** the response and stored value contain the lowercase code `wife`

#### Scenario: Valid custom family role

- **GIVEN** church X has an active custom role `guardian` and a request uses `familyRole` `guardian`
- **WHEN** the person is created
- **THEN** the stored value and response contain `guardian` and the role's configured label

#### Scenario: Unknown family role

- **GIVEN** a request whose `familyRole` is not a family role configured for the caller's church
- **WHEN** the person is created
- **THEN** the system returns HTTP 400 with a field error for `familyRole` and persists nothing

#### Scenario: Inactive family role

- **GIVEN** a request whose `familyRole` matches an inactive family role in the caller's church
- **WHEN** the person is created
- **THEN** the system returns HTTP 400 with a field error for `familyRole` and persists nothing

#### Scenario: Role configured only in another church

- **GIVEN** church Y has a custom role and church X does not
- **WHEN** a user for church X creates a person with that role code
- **THEN** the system returns HTTP 400 with a field error for `familyRole` and persists nothing

### Requirement: Search people

The system SHALL allow any authenticated user to search people in the JWT church via `GET /membership/people`, returning a paged `PageResponse` of person list read models. Queries SHALL be church-scoped. Requests use one-based `page` and `pageSize` parameters. The default page size SHALL be 20, the maximum SHALL be 100, and the allowed sort field SHALL be `name`.

#### Scenario: Name search
- **GIVEN** church X has people with matching and non-matching names
- **WHEN** the user searches with `name`
- **THEN** the response contains people whose first, middle, or last name contains the query case-insensitively

#### Scenario: Family filter
- **GIVEN** a family in church X has people
- **WHEN** the user filters by that `familyId`
- **THEN** the response contains only people in that family

#### Scenario: Cross-church filter
- **GIVEN** a family in church Y
- **WHEN** an authenticated user for church X filters by that family id
- **THEN** the response is an empty page and no church Y data or counts are disclosed

#### Scenario: Role and status filters
- **GIVEN** church X has people with different roles and statuses
- **WHEN** the user filters by `familyRole` or `statusCode`
- **THEN** the response contains only matching people from church X

#### Scenario: Unknown status filter
- **GIVEN** an authenticated user for church X
- **WHEN** the user filters by a status code not configured for church X
- **THEN** the response is an empty page and no error is raised

#### Scenario: Invalid family role filter
- **GIVEN** an authenticated user for church X
- **WHEN** the user supplies a `familyRole` code not configured for church X
- **THEN** the response is an empty page and no error is raised

#### Scenario: Church isolation
- **GIVEN** church Y has people matching the query
- **WHEN** an authenticated user for church X searches
- **THEN** no church Y person appears in `content` or the total counts

#### Scenario: Unauthenticated request
- **GIVEN** no valid JWT
- **WHEN** the user calls `GET /membership/people`
- **THEN** the system returns HTTP 401

#### Scenario: Paging normalization
- **GIVEN** an authenticated user for church X
- **WHEN** the user supplies a page below 1, a `pageSize` outside 1-100, or a non-numeric paging value
- **THEN** the system returns HTTP 200 using the configured first page, default size, or maximum size and no error

#### Scenario: Invalid sort
- **GIVEN** an authenticated user for church X
- **WHEN** the user supplies an unsupported sort field or direction
- **THEN** the system returns HTTP 400 with a ProblemDetail `allowedFields` response and no person data

### Requirement: Person list read model

Person list entries SHALL contain `id`, `name`, `familyId`, `familyName`, `familyRole`, `familyRoleLabel`, `dateOfBirth`, and `membershipInfo` with `statusCode` and the current `statusLabel`. They SHALL NOT contain `contactInfo`, social-network data, or audit fields; omitting those fields SHALL NOT change audit recording.

#### Scenario: Summary omits heavy and audit fields
- **GIVEN** a person with contact information, social networks, and audit fields
- **WHEN** the person appears in a search response
- **THEN** the entry contains no `contactInfo`, no social-network map, and no `createdBy`, `createdAt`, `updatedBy`, or `updatedAt`

#### Scenario: Resolved family name and status label
- **GIVEN** a person in a family with an inactive membership status
- **WHEN** the person appears in a search response
- **THEN** the entry contains the family's current `familyName` and the status's current `statusLabel`

#### Scenario: Resolved family role label
- **GIVEN** a person whose family role is configured for the church, including when the role is inactive
- **WHEN** the person appears in a search response
- **THEN** the entry contains the stored `familyRole` code and the current `familyRoleLabel`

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

#### Scenario: Resolved family role code and label
- **GIVEN** a person whose church family role is configured with code `guardian` and label `Guardian`
- **WHEN** the user calls `GET /membership/people/{id}`
- **THEN** the response contains `familyRole` `guardian` and `familyRoleLabel` `Guardian`, including when the role is inactive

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

## ADDED Requirements

### Requirement: Default family roles available before resolution

The system SHALL make the church's default family roles available before resolving `familyRole`, for both newly created churches and churches whose people were created before the change, without creating duplicate roles.

#### Scenario: New church without roles

- **GIVEN** a valid JWT for church X whose default family roles have not yet been materialized
- **WHEN** a person creation request resolves a default family role code
- **THEN** the default family roles are available, the valid code resolves, and no duplicate role is created

#### Scenario: Existing church with roles

- **GIVEN** a valid JWT for church X whose default family roles already exist
- **WHEN** a person creation request resolves a family role code
- **THEN** the existing family roles are reused and no duplicate role is created
