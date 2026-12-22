# Tasks

## 1. Page envelope and list contracts

- [x] 1.1 Add `PageResponse<T>` in `crosscutting.web` and map Spring Data `Page` metadata into it; verify unit tests cover content, page, size, totals, `first`, `last`, and an empty page.
- [x] 1.2 Add `FamilySummaryDto` and `PersonListItemDto` without rosters, contact data, social networks, or audit fields; verify compile and a serialization test asserts the omitted fields are absent.
- [x] 1.3 Add sort whitelists and `familyRole` validation, relying on `application.yml` for one-based page/pageSize defaults and bounds; verify tests cover default paging, clamped out-of-range paging, an invalid sort, and an invalid role.

## 2. Repository queries

- [x] 2.1 Add a church-scoped family page query with optional case-insensitive name search and a `name` sort whitelist; verify repository integration tests cover search, paging, totals, sorting, and cross-church isolation.
- [x] 2.2 Add a church-scoped person page query with optional name search and `familyId`, `familyRole`, and `statusCode` filters plus the `name` sort whitelist; verify repository integration tests cover each filter, paging, sorting, and a cross-church `familyId` returning an empty page.
- [x] 2.3 Load family names and status labels with the people page through the repository entity graph; verify repository integration tests resolve a page with no per-row family or status lookups.

## 3. Search services and read assembly

- [x] 3.1 Implement family search sort resolution, paging normalization, specification mapping, and summary mapping; verify unit tests cover default oldest-updated ordering, query filtering, empty results, and invalid sort.
- [x] 3.2 Implement people search sort resolution, paging, entity-graph family/status loading, and list mapping; verify unit tests cover default oldest-updated ordering, filters, an inactive status label, an unknown status returning an empty page, and cross-church isolation.
- [x] 3.3 Verify the people page query count stays constant as the page grows; add a statement-count or equivalent integration test and confirm no per-row family or status lookup.

## 4. Query-plan review and optional indexes

- [x] 4.1 Seed representative families and people and run `EXPLAIN` for both search queries; record whether the plans are acceptable and whether a migration is justified in the change notes.
- [x] 4.2 If the review shows a real need, add `membership/V4__add_membership_search_indexes.sql` with the justified indexes and verify `./mvnw flyway:migrate`-equivalent startup succeeds; otherwise record that no schema change ships.

## 5. Controllers, OpenAPI, and verification

- [x] 5.1 Add `GET /membership/families` with `name`, one-based `page`/`pageSize`, and sorting; verify integration tests cover 200, 401, 400 for invalid sort, clamped paging, default oldest-updated ordering, page metadata, name search, and church isolation.
- [x] 5.2 Add `GET /membership/people` with `name`, `familyId`, `familyRole`, `statusCode`, paging, and sorting; verify integration tests cover 200, 401, 400, default oldest-updated ordering, each filter, an unknown status empty page, a cross-church family empty page, and page metadata.
- [x] 5.3 Add OpenAPI annotations and tests for both search operations; verify the documented filters, one-based `page`/`pageSize`, `sort`, paged schemas, and 200/401/400 responses match the specs.
- [x] 5.4 Run `./mvnw clean compile`, `./mvnw test -Dtest=ArchitectureTest`, and the full `./mvnw test` suite with PostgreSQL and Keycloak available; verify all pass.

## Workflow follow-up

- Archive the change after the detail-read change is merged and review is complete.
- Sync the delta specs into `openspec/specs/membership/` during archive.
