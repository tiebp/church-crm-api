# Tasks

## 1. Schema and public contracts

- [ ] 1.1 Add `membership/V3__create_people_and_social_networks_table.sql` with UUID ids, audit columns, indexes, uniqueness, same-schema FKs, and no cross-schema FK; verify by running `PersonSchemaTest` against a clean database.
- [ ] 1.2 Add `PersonSchemaTest` asserting both tables, audit columns, per-person network-code uniqueness, cascade delete, and supporting unique indexes; verify the test passes.
- [ ] 1.3 Add immutable public records `CreatePersonDto`, `PersonNameDto`, `PersonContactInfoDto`, `PersonMembershipInfoDto`, and `PersonDto` with validation and blank-to-null normalization; verify with `PersonValidationTest`.
- [ ] 1.4 Add `PersonValidationTest` covering required/blank names, role codes, email/phone lengths, future and malformed dates, and social-network codes/handles; verify the test passes.

## 2. Persistence model and mapping

- [ ] 2.1 Add `Person` and `PersonSocialNetwork` entities plus embeddable name/contact/membership value objects with UUID ids and embedded `Audit`; verify `ArchitectureTest` accepts the entities.
- [ ] 2.2 Add package-private `PersonRepository` and `PersonSocialNetworkRepository` with church/family/status-scoped queries; verify with `PersonRepositoryTest`.
- [ ] 2.3 Add `PersonRepositoryTest` covering tenant-scoped lookups, inserted columns, and social-network cascade persistence; verify the test passes.
- [ ] 2.4 Add package-private MapStruct `PersonMapper` that maps audit fields and accepts resolved family name and status label; verify with `PersonMapperTest`.

## 3. Service and business rules

- [ ] 3.1 Implement package-private `PersonService.create` in the order seed defaults, resolve family, resolve active status, validate business rules, save and flush person plus social rows; verify with `PersonServiceTest`.
- [ ] 3.2 Add `PersonServiceTest` covering successful creation, null dates, blank normalization, unknown/inactive status, future dates, unknown network codes, and no-persistence-on-failure; verify the test passes.
- [ ] 3.3 Add `PersonStatusAvailabilityModuleTest` proving default statuses are available for new and existing churches and duplicate seeding stays idempotent; verify the module test passes.

## 4. Controller and API documentation

- [ ] 4.1 Add `PersonController` with `POST /membership/families/{familyId}/people`, `@OrganizationId UUID`, `ResponseEntity<PersonDto>`, `201`, and `Location: /people/{id}`; verify with `PersonControllerIntegrationTest`.
- [ ] 4.2 Add success integration cases for 201, body fields, `familyName`, `statusCode`, `statusLabel`, audit fields, and `Location`; verify the tests pass.
- [ ] 4.3 Add failure integration cases for 401, missing/nonexistent/cross-tenant family 404, unknown/inactive status 400 field errors, invalid fields 400 field errors, and no partial persistence; verify the tests pass.
- [ ] 4.4 Add OpenAPI annotations and `PersonOpenApiTest` asserting only the nested POST is documented and no person list/get/update/delete route is served; verify the test passes.

## 5. Verification

- [ ] 5.1 Run `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureTest`; verify compilation succeeds and all 8 ArchUnit rules pass.
- [ ] 5.2 Run `./mvnw test -Dtest='Person*'`; verify all unit, repository, module, controller, and OpenAPI tests for this change pass.
- [ ] 5.3 Run the full `./mvnw test` suite with PostgreSQL and Keycloak available; verify no regressions and confirm only intended files are changed.
