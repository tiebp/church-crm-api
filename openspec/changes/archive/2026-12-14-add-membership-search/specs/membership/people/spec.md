# Spec Delta

## ADDED Requirements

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

#### Scenario: Invalid family role filter
- **GIVEN** an authenticated user for church X
- **WHEN** the user supplies a `familyRole` outside `husband`, `wife`, `child`, or `other`
- **THEN** the system returns HTTP 400 with a field error for `familyRole`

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
Person list entries SHALL contain `id`, `name`, `familyId`, `familyName`, `familyRole`, `dateOfBirth`, and `membershipInfo` with `statusCode` and the current `statusLabel`. They SHALL NOT contain `contactInfo`, social-network data, or audit fields; omitting those fields SHALL NOT change audit recording.

#### Scenario: Summary omits heavy and audit fields
- **GIVEN** a person with contact information, social networks, and audit fields
- **WHEN** the person appears in a search response
- **THEN** the entry contains no `contactInfo`, no social-network map, and no `createdBy`, `createdAt`, `updatedBy`, or `updatedAt`

#### Scenario: Resolved family name and status label
- **GIVEN** a person in a family with an inactive membership status
- **WHEN** the person appears in a search response
- **THEN** the entry contains the family's current `familyName` and the status's current `statusLabel`

### Requirement: Paged people response
People search responses SHALL use a stable page envelope with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

#### Scenario: Envelope metadata
- **GIVEN** church X has 25 people and the user requests page 1 with pageSize 10
- **WHEN** the search response is returned
- **THEN** `content` contains 10 entries, `page` is 0, `size` is 10, `totalElements` is 25, `totalPages` is 3, `first` is true, and `last` is false

## MODIFIED Requirements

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
