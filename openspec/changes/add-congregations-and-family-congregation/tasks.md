# Tasks

## 1. Organization public contracts and internal congregation support

- [ ] 1.1 Add public organization-root records `PostCongregationDto`, `CongregationDto`, and `CongregationSummaryDto`, plus the public `CongregationDirectory` interface, following immutable records, Bean Validation, and normalized name/address construction in `design.md`; verify with `./mvnw clean compile` and `CongregationValidationTest` covering name/address validation and trimming/normalization.
- [ ] 1.2 Add `organization.internal` `CongregationRepository` (scoped `findByChurchIdAndId`, main lookup, and ordered list query), `CongregationMapper` (entity/detail/summary mappings with flattened audit fields and `churchId` from `church.id`), and typed errors `CongregationNotFoundException` and `CongregationConflictException` in `.errors`; verify with `CongregationMapperTest` and `./mvnw clean compile`.
- [ ] 1.3 Implement `CongregationService` implementing both congregation CRUD operations and `CongregationDirectory`: create non-main congregation for the JWT church with `ConflictSafeSave`/typed fallback, list in main-first then name/id order, scoped get, and directory lookups returning empty for unknown/cross-church ids; verify with `CongregationServiceTest` covering every branch.
- [ ] 1.4 Add `CongregationController` at `/congregations` with ADMIN-protected POST, authenticated GET list, authenticated GET by id, `@OrganizationId UUID`, `ResponseEntity` returns, `Location` header, validation, and OpenAPI annotations; verify with `CongregationControllerTest` for status codes, headers, DTO shapes, and security annotations.
- [ ] 1.5 Add congregation controller integration tests covering ADMIN creation (201, Location, detail/audit fields, `isMain: false`, ignored request `churchId`/`isMain`, optional/normalized address), unauthenticated 401, non-admin 403, validation 400, list order and church isolation, and get found/unknown/cross-church 404; verify with `./mvnw test -Dtest=CongregationControllerIntegrationTest`.
- [ ] 1.6 Add `CongregationSchemaTest` verifying the existing partial unique index rejects a second main congregation and that creating a non-main congregation leaves the existing main unchanged; verify with `./mvnw test -Dtest=CongregationSchemaTest`.
- [ ] 1.7 Add `CongregationOpenApiTest` asserting the three congregation operations and bearer security are documented with no update/delete operations; update `tests/organization/requests.http` with create/list/get examples and update `docs/adr/README.md` known-gaps pagination note for the unpaged congregation list; verify with `./mvnw test -Dtest=CongregationOpenApiTest` and review the sample requests against the OpenAPI paths.

## 2. Membership schema and family public contracts

- [ ] 2.1 Add Flyway migration `src/main/resources/db/migration/membership/V5__add_family_congregation.sql` to add nullable `congregation_id`, backfill existing families from each church's main congregation, set `NOT NULL`, and create `idx_families_congregation_id` with no cross-schema foreign key; verify with `FamilyCongregationSchemaTest` covering the column/index/no-FK/null rejection and backfill behavior.
- [ ] 2.2 Add public `PatchFamilyDto` with optional trimmed/validated `name` and optional `congregationId`, and add `congregationId` to `PostFamilyDto`, `FamilyDto`, and `FamilySummaryDto`; extend validation/serialization tests (`FamilyValidationTest`, `MembershipListDtoSerializationTest`) for patch omission, blank/empty/short/long name behavior, and read-model serialization; verify with `./mvnw test -Dtest=FamilyValidationTest,MembershipListDtoSerializationTest`.

## 3. Family persistence and service behavior

- [ ] 3.1 Add `congregationId` to `Family` (`@Column(name = "congregation_id", nullable = false)`), add `existsByChurchIdAndNameIgnoreCaseAndIdNot` to `FamilyRepository`, update `FamilyMapper` to map `congregationId` to detail/summary read models and ignore the raw value in `toEntity(PostFamilyDto)`, and add `FamilyCongregationNotFoundException`, `FamilyMainCongregationNotFoundException`, and `PatchFamilyNameConflictResolver` in `.errors`/`.resolvers`; verify with `FamilyMapperTest`, `FamilyRepositoryTest`, and `./mvnw clean compile`.
- [ ] 3.2 Implement family creation congregation resolution (provided scoped lookup, omitted main lookup, typed 404 errors) and `FamilyService.update` PATCH flow (scoped load, no-op/empty patch without saving, duplicate-name pre-check excluding self, congregation lookup, effective-change check, `ConflictSafeSave` with patch resolvers/fallback, roster-preserving response); update `FamilyServiceTest` constructor stubs and add unit tests for all creation/update branches and audit behavior; verify with `./mvnw test -Dtest=FamilyServiceTest`.
- [ ] 3.3 Add `PATCH /membership/families/{id}` to `FamilyController` with `@Valid @RequestBody PatchFamilyDto`, `@OrganizationId UUID`, bearer/OpenAPI annotations, and 200/400/401/404/409/500 documentation; verify with `./mvnw clean compile` and controller/integration tests in group 4.

## 4. Family integration coverage, fixtures, and documentation

- [ ] 4.1 Expand `FamilyControllerIntegrationTest` with real church/main-congregation fixtures covering default main assignment, provided congregation assignment, unknown/cross-church congregation 404, PATCH name/congregation/both/empty behavior, validation 400s, duplicate 409 (including own-name case change), missing/cross-church family 404, 401 and role-less JWT access, audit preservation/update, and roster non-modification; verify with `./mvnw test -Dtest=FamilyControllerIntegrationTest`.
- [ ] 4.2 Update family search/query-count/OpenAPI/error tests (`FamilySearchControllerIntegrationTest`, `FamilyGetQueryCountTest`, `FamilyOpenApiTest`, `FamilyErrorHandlingTest`) for `congregationId` read models, required fixtures, PATCH OpenAPI documentation/no DELETE, and error contracts; verify with `./mvnw test -Dtest=FamilySearchControllerIntegrationTest,FamilyGetQueryCountTest,FamilyOpenApiTest,FamilyErrorHandlingTest`.
- [ ] 4.3 Update person and shared tests/fixtures that insert families or instantiate `Family` directly for the new required `congregation_id`/DTO shape (including `PersonServiceTest`, `PersonSearchControllerIntegrationTest`, `PersonStatusAvailabilityModuleTest`, `PersonSearchQueryCountTest`, `PersonFamilyRoleAvailabilityModuleTest`, `PersonControllerIntegrationTest`, `PersonRepositoryTest`, and `PersonSchemaTest` as affected); verify with `./mvnw test -Dtest=PersonServiceTest,PersonSearchControllerIntegrationTest,PersonStatusAvailabilityModuleTest,PersonSearchQueryCountTest,PersonFamilyRoleAvailabilityModuleTest,PersonControllerIntegrationTest,PersonRepositoryTest,PersonSchemaTest`.
- [ ] 4.4 Update `tests/membership/families.http`, `tests/membership/all.http`, and `tests/organization/requests.http` with congregation creation/listing/get, family creation with/without `congregationId`, and family PATCH examples; verify sample paths, payloads, and statuses match the implemented endpoints and OpenAPI tests.

## 5. Final verification

- [ ] 5.1 Run `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureTest,ChurchCrmApiApplicationTests`; verify all 8 ArchUnit rules, endpoint/entity conventions, and `ApplicationModules.verify()` pass with `membership -> organization` public contracts only.
- [ ] 5.2 Run the full `./mvnw test` suite with PostgreSQL/Keycloak available; verify all unit, integration, module, schema, OpenAPI, and migration tests pass, and record any infrastructure limitation if the full suite cannot run locally.

## Workflow follow-up

- Archive the change after review and all verification tasks pass.
- Verify the archived specs and change artifacts after archiving.
