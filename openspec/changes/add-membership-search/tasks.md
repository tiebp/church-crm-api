# Tasks

## 1. Page envelope and list contracts

- [ ] 1.1 Add `PageResponse<T>` in `crosscutting.web` and map Spring Data `Page` metadata into it; verify unit tests cover content, page, size, totals, `first`, `last`, and an empty page.
- [ ] 1.2 Add `FamilySummaryDto` and `PersonListItemDto` without rosters, contact data, social networks, or audit fields; verify compile and a serialization test asserts the omitted fields are absent.
- [ ] 1.3 Add validation for page, size, sort whitelists, and `familyRole`; verify unit tests cover the default page size, the 100 maximum, an invalid page, an invalid sort, and an invalid role.

## 2. Repository queries

- [ ] 2.1 Add a church-scoped family page query with optional case-insensitive name search and a `name` sort whitelist; verify repository integration tests cover search, paging, totals, sorting, and cross-church isolation.
- [ ] 2.2 Add a church-scoped person page query with optional name search and `familyId`, `familyRole`, and `statusCode` filters plus the `lastName`/`firstName`/`createdAt` sort whitelist; verify repository integration tests cover each filter, paging, sorting, and a cross-church `familyId` returning an empty page.
- [ ] 2.3 Add batch queries for family names and status labels used by the people page; verify repository integration tests resolve a page with one family query and one status query and no N+1 lookups.

## 3. Search services and read assembly

- [ ] 3.1 Implement family search validation, paging, and summary mapping; verify unit tests cover defaults, query filtering, empty results, and invalid parameters.
- [ ] 3.2 Implement people search validation, paging, batch family/status resolution, and list mapping; verify unit tests cover filters, an inactive status label, an unknown status returning an empty page, and cross-church isolation.
- [ ] 3.3 Verify the people page query count stays constant as the page grows; add a statement-count or equivalent integration test and confirm no per-row family or status lookup.

## 4. Query-plan review and optional indexes

- [ ] 4.1 Seed representative families and people and run `EXPLAIN` for both search queries; record whether the plans are acceptable and whether a migration is justified in the change notes.
- [ ] 4.2 If the review shows a real need, add `membership/V4__add_membership_search_indexes.sql` with the justified indexes and verify `./mvnw flyway:migrate`-equivalent startup succeeds; otherwise record that no schema change ships.

## 5. Controllers, OpenAPI, and verification

- [ ] 5.1 Add `GET /membership/families` with `q`, paging, and sorting; verify integration tests cover 200, 401, 400, page metadata, name search, and church isolation.
- [ ] 5.2 Add `GET /membership/people` with `q`, `familyId`, `familyRole`, `statusCode`, paging, and sorting; verify integration tests cover 200, 401, 400, each filter, an unknown status empty page, a cross-church family empty page, and page metadata.
- [ ] 5.3 Add OpenAPI annotations and tests for both search operations; verify the documented query parameters, paged schemas, and 200/401/400 responses match the specs.
- [ ] 5.4 Run `./mvnw clean compile`, `./mvnw test -Dtest=ArchitectureTest`, and the full `./mvnw test` suite with PostgreSQL and Keycloak available; verify all pass.

## Workflow follow-up

- Archive the change after the detail-read change is merged and review is complete.
- Sync the delta specs into `openspec/specs/membership/` during archive.
