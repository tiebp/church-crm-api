# Spec Delta

## ADDED Requirements

### Requirement: Search families
The system SHALL allow any authenticated user to search families in the JWT church via `GET /membership/families`, returning a paged `PageResponse` of family summary read models. Queries SHALL be church-scoped. The default page size SHALL be 20, the maximum SHALL be 100, and the allowed sort field SHALL be `name`.

#### Scenario: Default listing
- **GIVEN** church X has families and no query parameters are supplied
- **WHEN** an authenticated user for church X calls `GET /membership/families`
- **THEN** the system returns HTTP 200 with page 0, the default size, families ordered by name ascending, and total counts for church X only

#### Scenario: Name search
- **GIVEN** church X has families named `Doe` and `Smith`
- **WHEN** the user searches with `q=do`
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

#### Scenario: Invalid paging or sort
- **GIVEN** an authenticated user for church X
- **WHEN** the user supplies a negative page, a size outside 1-100, or an unsupported sort field or direction
- **THEN** the system returns HTTP 400 with a ProblemDetail field error and no family data

### Requirement: Family summary read model
Family list entries SHALL contain `id`, `churchId`, `name`, `address`, and `weddingDate`. They SHALL NOT embed a roster or audit fields; omitting those fields from list entries SHALL NOT change audit recording.

#### Scenario: Summary omits roster and audit
- **GIVEN** a family with people
- **WHEN** the family appears in a search response
- **THEN** its entry contains no `people` roster and no `createdBy`, `createdAt`, `updatedBy`, or `updatedAt` fields

### Requirement: Paged family response
Family search responses SHALL use a stable page envelope with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

#### Scenario: Envelope metadata
- **GIVEN** church X has 25 families and the user requests page 0 with size 10
- **WHEN** the search response is returned
- **THEN** `content` contains 10 entries, `page` is 0, `size` is 10, `totalElements` is 25, `totalPages` is 3, `first` is true, and `last` is false
