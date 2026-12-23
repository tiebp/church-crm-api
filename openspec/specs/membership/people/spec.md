# Membership People Specification

## Purpose

Defines church-scoped creation of a person inside an existing family, including validation, membership status resolution, social-network persistence, tenant isolation, audit fields, and the creation-only API contract.

## Requirements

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

#### Scenario: Family role label in response

- **GIVEN** a successful person creation using an active family role
- **WHEN** the response is returned
- **THEN** `familyRole` contains the submitted role code and `familyRoleLabel` contains that role's configured label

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

### Requirement: Person endpoint surface
The system SHALL expose `POST /membership/people`, `GET /membership/people`, and `GET /membership/people/{id}` for people. Update and delete operations are not supported.

#### Scenario: OpenAPI exposes creation and detail
- **GIVEN** the generated OpenAPI document
- **WHEN** person paths are inspected
- **THEN** the flat POST and GET-by-id operations are documented and no update or delete operation is documented

#### Scenario: OpenAPI exposes search
- **GIVEN** the generated OpenAPI document
- **WHEN** person paths are inspected
- **THEN** the flat GET list operation is documented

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

### Requirement: Order people search results
The system SHALL order people search results by `updatedAt` ascending by default. When the user supplies a `name` sort, the system SHALL map it to last name and first name, apply it first, and append `updatedAt` ascending as the final tie-breaker.

#### Scenario: Default ordering
- **GIVEN** church X has people with different update times and no sort is supplied
- **WHEN** an authenticated user for church X calls `GET /membership/people`
- **THEN** the system returns HTTP 200 with people ordered by `updatedAt` ascending

#### Scenario: Name sort with update tie-break
- **GIVEN** church X has people with duplicate and distinct names
- **WHEN** the user supplies `sort=name,desc`
- **THEN** the response orders people by last name and first name descending, with `updatedAt` ascending as the final tie-breaker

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

### Requirement: Paged people response
People search responses SHALL use a stable page envelope with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

#### Scenario: Envelope metadata
- **GIVEN** church X has 25 people and the user requests page 1 with pageSize 10
- **WHEN** the search response is returned
- **THEN** `content` contains 10 entries, `page` is 0, `size` is 10, `totalElements` is 25, `totalPages` is 3, `first` is true, and `last` is false
