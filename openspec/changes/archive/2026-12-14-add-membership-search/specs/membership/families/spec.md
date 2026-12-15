# Spec Delta

## ADDED Requirements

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
Family list entries SHALL contain `id`, `churchId`, `name`, `address`, and `weddingDate`. They SHALL NOT embed a roster or audit fields; omitting those fields from list entries SHALL NOT change audit recording.

#### Scenario: Summary omits roster and audit
- **GIVEN** a family with people
- **WHEN** the family appears in a search response
- **THEN** its entry contains no `people` roster and no `createdBy`, `createdAt`, `updatedBy`, or `updatedAt` fields

### Requirement: Paged family response
Family search responses SHALL use a stable page envelope with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

#### Scenario: Envelope metadata
- **GIVEN** church X has 25 families and the user requests page 1 with pageSize 10
- **WHEN** the search response is returned
- **THEN** `content` contains 10 entries, `page` is 0, `size` is 10, `totalElements` is 25, `totalPages` is 3, `first` is true, and `last` is false

## MODIFIED Requirements

### Requirement: Family endpoint surface
The system SHALL expose `POST /membership/families`, `GET /membership/families`, and `GET /membership/families/{id}` for families. Update and delete operations are not supported.

#### Scenario: OpenAPI exposes creation and detail
- **GIVEN** the generated OpenAPI document
- **WHEN** family paths are inspected
- **THEN** the POST and GET-by-id operations are documented and no update or delete operation is documented

#### Scenario: OpenAPI exposes search
- **GIVEN** the generated OpenAPI document
- **WHEN** family paths are inspected
- **THEN** the GET list operation is documented
