# Membership People Specification

## Purpose

Defines church-scoped creation of a person inside an existing family, including validation, membership status resolution, social-network persistence, tenant isolation, audit fields, and the creation-only API contract.

## Requirements

### Requirement: Create a person in an existing family

The system SHALL allow any authenticated user to create one person in an existing family belonging to the church identified by the JWT `organization_id` claim via `POST /membership/families/{familyId}/people`.

#### Scenario: Successful creation

- **GIVEN** a valid JWT for church X and an existing family in church X
- **WHEN** the client submits a valid person creation request to the nested family path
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

The system SHALL return HTTP 201 with the created person body and a `Location` header of `/people/{id}`.

#### Scenario: Response body and location

- **GIVEN** a successful person creation
- **WHEN** the response is returned
- **THEN** the body contains the server-generated `id`, the JWT `churchId`, the path `familyId`, the family's `familyName`, the submitted fields, and non-null audit fields, and the `Location` header is `/people/{id}`

#### Scenario: Status label in response

- **GIVEN** a successful person creation using an active status
- **WHEN** the response is returned
- **THEN** `membershipInfo.statusCode` contains the submitted code and `membershipInfo.statusLabel` contains that status's configured label

### Requirement: Church-scoped family resolution

The system SHALL resolve `familyId` only within the caller's church and SHALL return HTTP 404, never HTTP 403, when the family is absent or belongs to another church.

#### Scenario: Missing family path identifier

- **GIVEN** a request to the person creation path without a `familyId` segment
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

### Requirement: Church identity comes only from the JWT

The system SHALL assign the person to the church in the JWT `organization_id` claim and SHALL ignore any `churchId` supplied in the request.

#### Scenario: Request churchId is ignored

- **GIVEN** a JWT for church X and a request body containing `churchId` for church Y
- **WHEN** the person is created
- **THEN** the response `churchId` is church X and the person belongs to church X

### Requirement: No automatic family creation

The system SHALL create a family only through the family creation capability and SHALL NOT create, infer, or mutate a family while creating a person.

#### Scenario: Failed creation leaves no family

- **GIVEN** a person creation request that fails validation or family lookup
- **WHEN** the request is rejected
- **THEN** no person and no family are persisted

#### Scenario: Last name does not create a family

- **GIVEN** a valid person creation request whose `name.lastName` does not match an existing family name
- **WHEN** the person is created
- **THEN** no new family is created from the last name

### Requirement: Default statuses available before resolution

The system SHALL make the church's default membership statuses available before resolving `statusCode`, for both newly created churches and churches that already have statuses, without creating duplicate statuses.

#### Scenario: New church without statuses

- **GIVEN** a valid JWT for church X whose default statuses have not yet been materialized
- **WHEN** a person creation request resolves a default status code
- **THEN** the default statuses are available, the valid code resolves, and no duplicate status is created

#### Scenario: Existing church with statuses

- **GIVEN** a valid JWT for church X whose default statuses already exist
- **WHEN** a person creation request resolves a status code
- **THEN** the existing statuses are reused and no duplicate status is created

### Requirement: Active status resolution

The system SHALL require `membershipInfo.statusCode` to match an active membership status for the caller's church and SHALL return HTTP 400 with a field-level error for unknown or inactive codes.

#### Scenario: Unknown status code

- **GIVEN** a valid family in church X and a status code not configured for church X
- **WHEN** the client submits a person creation request
- **THEN** the system returns HTTP 400 with a field error for `membershipInfo.statusCode` and persists nothing

#### Scenario: Inactive status code

- **GIVEN** a valid family in church X and an inactive status with the submitted code
- **WHEN** the client submits a person creation request
- **THEN** the system returns HTTP 400 with a field error for `membershipInfo.statusCode` and persists nothing

### Requirement: Person name validation

The system SHALL require a non-blank `lastName` of 1-100 characters after trimming, and SHALL accept optional `firstName` of 1-50 characters and `middleName` of 1-100 characters after trimming, treating blank optional values as absent.

#### Scenario: Missing or blank last name

- **GIVEN** a person creation request with a null, empty, or whitespace-only `name.lastName`
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `name.lastName`

#### Scenario: Optional names are trimmed

- **GIVEN** a request whose optional names have leading or trailing whitespace
- **WHEN** the person is created
- **THEN** the response contains the trimmed values

#### Scenario: Blank optional names are absent

- **GIVEN** a request whose optional names are empty or whitespace only
- **WHEN** the person is created
- **THEN** the response contains null for those names

#### Scenario: Name too long

- **GIVEN** a request whose name field exceeds its maximum length
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for that name field

### Requirement: Family role validation

The system SHALL require `familyRole` to be one of the exact lowercase codes `husband`, `wife`, `child`, or `other`, and SHALL reject unknown values with a field-level HTTP 400.

#### Scenario: Valid family role

- **GIVEN** a request whose `familyRole` is `wife`
- **WHEN** the person is created
- **THEN** the response and stored value contain the lowercase code `wife`

#### Scenario: Unknown family role

- **GIVEN** a request whose `familyRole` is an unknown value or a legacy enum spelling
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `familyRole`

### Requirement: Optional dates

The system SHALL accept ISO-8601 `YYYY-MM-DD` dates, SHALL preserve omitted dates as null without placeholder values, and SHALL reject any supplied date in the future with a field-level HTTP 400.

#### Scenario: Birth date omitted

- **GIVEN** a request without `dateOfBirth`
- **WHEN** the person is created
- **THEN** the response contains null and the stored birth date is NULL

#### Scenario: Membership dates omitted

- **GIVEN** a request without any membership dates
- **WHEN** the person is created
- **THEN** the response and stored values are null for baptism, membership, and friend dates

#### Scenario: Future date rejected

- **GIVEN** a request with a future `dateOfBirth`, `baptismDate`, `membershipDate`, or `friendDate`
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for that field

#### Scenario: Malformed date rejected

- **GIVEN** a request with a date that is not a valid `YYYY-MM-DD` value
- **WHEN** the request is processed
- **THEN** the system returns HTTP 400 with a field error for that field

### Requirement: Contact information validation

The system SHALL accept `contactInfo` as null or an object whose supplied phone numbers are 3-20 characters, email is valid and at most 254 characters, and blank optional values are treated as absent.

#### Scenario: Contact information omitted

- **GIVEN** a request without `contactInfo`
- **WHEN** the person is created
- **THEN** the response contains null contact information

#### Scenario: Blank phone normalized to absent

- **GIVEN** a request whose phone fields are empty or whitespace only
- **WHEN** the person is created
- **THEN** the response contains null for those phone fields

#### Scenario: Invalid email

- **GIVEN** a request whose `contactInfo.email` is malformed or longer than 254 characters
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `contactInfo.email`

#### Scenario: Invalid phone length

- **GIVEN** a request whose supplied phone is shorter than 3 or longer than 20 characters
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for that phone field

### Requirement: Social network validation

The system SHALL accept `contactInfo.socialNetwork` as omitted or empty, SHALL allow only the codes `facebook`, `x`, `linkedin`, and `instagram`, and SHALL require each handle to be 1-200 characters after trimming.

#### Scenario: Social networks omitted or empty

- **GIVEN** a request that omits `socialNetwork` or supplies an empty map
- **WHEN** the person is created
- **THEN** no `social_networks` value is persisted and the response contains no social-network entries

#### Scenario: Unknown network code

- **GIVEN** a request whose `socialNetwork` contains a code other than the allowed codes
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `contactInfo.socialNetwork`

#### Scenario: Supplied networks are persisted and returned

- **GIVEN** a request with one or more valid social-network codes and handles
- **WHEN** the person is created
- **THEN** each network and handle is persisted and returned in `contactInfo.socialNetwork`

#### Scenario: Invalid handle

- **GIVEN** a request whose social-network handle is blank or longer than 200 characters after trimming
- **WHEN** the request is validated
- **THEN** the system returns HTTP 400 with a field error for `contactInfo.socialNetwork`

### Requirement: Atomic person creation

The system SHALL persist the person, including its social networks, atomically and SHALL leave no partial person data when any validation or lookup fails.

#### Scenario: Successful atomic creation

- **GIVEN** a valid person creation request with social networks
- **WHEN** the person is created
- **THEN** exactly one person with exactly the supplied social networks is persisted

#### Scenario: Failure after status lookup leaves no person

- **GIVEN** a request that passes family and status lookup but fails a later validation or persistence step
- **WHEN** the request is rejected
- **THEN** no person and no social-network data are persisted

### Requirement: Person audit

The system SHALL record `createdBy`, `createdAt`, `updatedBy`, and `updatedAt` for every created person using the authenticated principal and server-generated timestamps.

#### Scenario: Audit fields populated

- **GIVEN** a person created by an authenticated user
- **WHEN** the response is returned
- **THEN** `createdBy` and `updatedBy` identify that user and `createdAt` and `updatedAt` are set

### Requirement: Person persistence schema

The system SHALL create the `membership.people` table in Flyway migration `membership/V3__create_people_and_social_networks_table.sql` with UUID identifiers, audit columns, church and family indexes, a JSONB `social_networks` column, and no cross-schema foreign key. Social networks SHALL be stored as a JSON object keyed by network code on the person row, with no child table.

#### Scenario: Migration creates table and constraints

- **GIVEN** a database without the person table
- **WHEN** Flyway runs the person migration
- **THEN** the `membership.people` table, UUID primary key, audit columns, lookup indexes, and JSONB `social_networks` column exist

#### Scenario: Social networks are stored on the person

- **GIVEN** a person with social networks
- **WHEN** the person is persisted
- **THEN** the `social_networks` JSONB column contains exactly the supplied code-to-handle entries and no separate social-network table is required

### Requirement: Error contract

The system SHALL return RFC 9457 ProblemDetail errors with HTTP 400 field errors for validation, HTTP 401 for a missing or invalid JWT, HTTP 404 for family lookup failures, and HTTP 500 with a generic message for unexpected failures.

#### Scenario: Validation error shape

- **GIVEN** a creation request that fails field validation
- **WHEN** the system rejects it
- **THEN** the response is HTTP 400 with a ProblemDetail containing `fieldErrors`

#### Scenario: Unexpected failure

- **GIVEN** an unexpected server failure during creation
- **WHEN** the system responds
- **THEN** the response is HTTP 500 with a generic ProblemDetail that exposes no internal details

### Requirement: Only person creation endpoint

The system SHALL expose only `POST /membership/families/{familyId}/people` for people in this change and SHALL NOT add list, get, update, or delete person endpoints.

#### Scenario: OpenAPI exposes only person creation

- **GIVEN** the generated OpenAPI document
- **WHEN** person paths are inspected
- **THEN** only the nested POST operation is documented and no list, get, update, or delete person operation is documented

#### Scenario: No person read route

- **GIVEN** a person in church X and an authenticated user for church Y
- **WHEN** the user calls `GET /people/{id}`
- **THEN** the system returns HTTP 404 and does not return HTTP 403 or person data
