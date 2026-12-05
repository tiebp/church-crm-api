# Tasks

## 1. ADR and DTO contracts

- [ ] 1.1 Create `docs/adr/0018-separate-write-and-read-dtos.md` with context, decision, alternatives, and consequences; update the `docs/adr/README.md` index and verify the number and links render correctly.
- [ ] 1.2 Add `PostFamilyDto`, `PostFamilyAddressDto`, `PostPersonDto`, `PostPersonNameDto`, `PostPersonContactInfoDto`, and `PostPersonMembershipInfoDto`; verify `./mvnw clean compile` and record validation tests pass.
- [ ] 1.3 Add read records `FamilyDto` with `List<PersonDto> people`, `FamilyAddressDto`, `PersonDto`, `PersonNameDto`, `PersonContactInfoDto`, and `PersonMembershipInfoDto`; verify `./mvnw clean compile` and no read record carries write validation.
- [ ] 1.4 Remove `CreateFamilyDto` and `CreatePersonDto` and update all imports and usages; verify `./mvnw clean compile` and no reference to the old names remains.

## 2. Mappers and read assembly

- [ ] 2.1 Update `FamilyMapper` and `PersonMapper` to map the new write records to entities and entities to read records, ignoring id and audit on input; verify mapper unit tests cover nested address, name, contact, and membership fields.
- [ ] 2.2 Add roster and status-label assembly that resolves `familyName`, includes inactive statuses, sorts by family role then last name, first name, and id, and returns an empty list for a family without people; verify unit tests for each case.

## 3. Flat person creation route

- [ ] 3.1 Change `PersonController` creation to `POST /membership/people` with required `familyId` in `PostPersonDto` and `Location: /membership/people/{id}`; verify an integration test asserts 201, the resolvable Location, 400 for a missing `familyId`, and 404 for an absent or cross-church family.
- [ ] 3.2 Update `PersonService.create` to load the family by church and id, reject a missing or cross-church family with 404, and persist the person under the JWT church; verify service unit tests and the creation integration tests pass.
- [ ] 3.3 Remove the old nested person-creation route and update its OpenAPI assertions; verify the OpenAPI test shows only the flat POST and no nested operation.

## 4. Family and person detail reads

- [ ] 4.1 Add church-scoped repository reads `findByChurchIdAndId`, `findByChurchIdAndFamilyId`, and the status lookup needed for labels; verify repository integration tests cover same-church hits and cross-church misses.
- [ ] 4.2 Implement `FamilyService.getById` and `GET /membership/families/{id}` returning `FamilyDto` with its roster; verify integration tests cover 200, empty roster, cross-church 404, roster order, resolved status labels, and audit fields.
- [ ] 4.3 Implement `PersonService.getById` and `GET /membership/people/{id}` returning `PersonDto`; verify integration tests cover 200, 401, 404 for absent and cross-church people, resolved family name, and resolved status label.
- [ ] 4.4 Add OpenAPI annotations and tests for both GET operations; verify the OpenAPI test documents the read schemas, 200/401/404 responses, and the flat person route.

## 5. Verification

- [ ] 5.1 Run `./mvnw clean compile` and `./mvnw test -Dtest=ArchitectureTest`; verify all eight ArchUnit rules and compilation pass.
- [ ] 5.2 Run `./mvnw test` with PostgreSQL and Keycloak available; verify the full suite passes.

## Workflow follow-up

- Archive the change after review and after the search change is merged or explicitly sequenced.
- Sync the delta specs into `openspec/specs/membership/` during archive.
