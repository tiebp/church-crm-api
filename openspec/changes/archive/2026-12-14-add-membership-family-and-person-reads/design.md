# Design

## Context

See `proposal.md` for motivation and the two delta specs for behavior. The `membership` module already owns `Family`, `Person`, and `MembershipStatus`; `Person` and `Family` use scalar `churchId`/`familyId` references rather than JPA relationships. Creation is POST-only, and `Location` points at routes that do not exist. `MembershipStatusService.getById` is the existing church-scoped read reference. ADR-0003, ADR-0004, and ADR-0005 govern tenant scope and 404 behavior; ADR-0009 and ADR-0010 govern persistence and entity shape; ADR-0011, ADR-0013, ADR-0014, and ADR-0015 govern DTOs, errors, ArchUnit, and OpenAPI. This change introduces ADR-0018 for the write/read contract split.

## Goals / Non-Goals

**Goals:**

- Serve `GET /membership/families/{id}` with an embedded roster and `GET /membership/people/{id}`.
- Make both creation `Location` headers resolve to real read endpoints.
- Split write request DTOs from read response DTOs, including nested value records, under ADR-0018.
- Move person creation to a flat `/membership/people` route with `familyId` in the body.
- Resolve `familyName` and current `statusLabel` at read time with batch lookups.

**Non-Goals:**

- No list, search, pagination, filtering, or sorting; that is `add-membership-search`.
- No update, patch, or delete endpoints.
- No JPA relationships between `Person`, `Family`, and `MembershipStatus`.
- No Flyway migration, new table, index, domain event, or Keycloak lifecycle change.
- No member counts, roster pagination, or global DTO refactor outside `membership`.

## Decisions

### 1. ADR-0018 separates write and read DTOs

Write request records are `PostFamilyDto`, `PostFamilyAddressDto`, `PostPersonDto`, `PostPersonNameDto`, `PostPersonContactInfoDto`, and `PostPersonMembershipInfoDto`. Read records are `FamilyDto`, `FamilyAddressDto`, `PersonDto`, `PersonNameDto`, `PersonContactInfoDto`, and `PersonMembershipInfoDto`. `FamilyDto` carries `List<PersonDto> people`; `PostPersonDto` carries the required `familyId`. No record is shared between request and response, even when fields currently match.

Why: write validation and normalization stop leaking into read schemas, `PersonMembershipInfoDto` no longer carries both required `statusCode` and read-only `statusLabel`, and each side can evolve independently. Alternatives: share identical nested records (rejected by the chosen strict rule); one record per resource with `READ_ONLY` fields (rejected as mixed concerns).

### 2. Family detail embeds the roster

`GET /membership/families/{id}` returns `FamilyDto` with its people. Households are small, so the roster is not paginated. `POST /membership/families` returns the same read model with `people: []`. Roster order is family role (`husband`, `wife`, `child`, `other`), then last name, first name, and id; sorting happens in the service after one family-scoped query.

Why: one atomic request for a family detail screen and one canonical person representation. Alternatives: a separate `GET .../people` roster endpoint (not needed until filtering/pagination exists); returning only a summary from POST (the read model stays consistent instead).

### 3. Person is a flat membership resource

Creation moves to `POST /membership/people` with `familyId` in the body, and reads use `GET /membership/people/{id}`. The `Location` header becomes `/membership/people/{id}`. The old nested creation route is removed.

Why: the route now matches the module prefix used by `/membership/families` and `/membership/statuses`, and person detail is first-class. A missing `familyId` is a 400 field error; an absent or cross-church family is still 404. Alternatives: keep the nested route (rejected as inconsistent), singular `/membership/person` (rejected because every other collection route is plural), top-level `/people` (rejected as the only non-module route).

### 4. Read assembly uses batch resolution, not JPA relations

`FamilyService.getById` loads the family by `(churchId, id)`, loads its people by `(churchId, familyId)`, collects distinct status codes, fetches statuses with one `(churchId, code IN ...)` query, and maps the roster. `PersonService.getById` loads the person by `(churchId, id)`, then loads the family and the status by church-scoped keys. Repository methods use church and family indexes already present from V2/V3.

Why: the entity model keeps scalar references per ADR-0010, and batching avoids N+1 without introducing joins that duplicate rows. Alternatives: add `@ManyToOne` relations (rejected: read convenience is not a reason to change the write model); join-fetch projections (deferred to search where query shapes are more complex).

### 5. Status labels are resolved on every read

`statusCode` is persisted; `statusLabel` is never stored. Reads resolve the current label from `membership_statuses`, including inactive statuses, so a label rename or deactivation is reflected immediately. A missing status row is impossible under the V3 foreign key; if data is corrupted, the response maps a null label rather than failing the read.

### 6. Tenant scope and access

Both controllers take `@OrganizationId UUID` and pass it to church-scoped service methods (ADR-0004). Missing and cross-church resources throw `FamilyNotFoundException` or `PersonNotFoundException`, which extend `NotFoundException` and produce 404, never 403 (ADR-0005). Any authenticated user may read, consistent with creation; `SecurityConfig` already requires authentication. Roster responses include contact and social-network data, so logging continues to exclude personal data.

### 7. Tests follow the four levels

Unit tests cover read mappers, label resolution, roster ordering, and service 404 branches. Integration tests use real PostgreSQL and JWT helpers for 200, 401, 404, cross-church access, empty rosters, Location resolution, and roster contents. OpenAPI tests assert the two GET operations and the flat POST, and ArchUnit enforces ADR-0014. Existing creation tests move to the new route and DTO names.

## Risks / Trade-offs

- [Breaking DTO names and person route] -> Update every in-repo consumer and test, document the change in the proposal, and coordinate the UI before release. The API is young and no external consumer is known.
- [Roster reads could become N+1] -> One people query plus one batch status query per family read; family name comes from the already-loaded family.
- [Family detail returns PII for all members] -> Church-scoped access, any authenticated user, no PII logging; access policy can be tightened later without changing the read shape.
- [Roster order is implemented in memory] -> Household rosters are small; ordering is deterministic and easy to test.
- [Old nested person route disappears] -> Remove it in the same deploy and update OpenAPI/integration tests; clients must use `/membership/people`.

## Migration Plan

1. Write ADR-0018 and update `docs/adr/README.md`.
2. Add the split DTO records and update MapStruct mappings before controller changes.
3. Move person creation and add both GET endpoints; update `Location` values.
4. Deploy with no database migration; the existing schema and indexes support the reads.
5. Roll back by reverting the deploy; no data changes are involved.

## Open Questions

None.
