# Proposal

## Why

Churches already receive a main congregation when created, but congregations have no management API and families have no congregation association, so administrators cannot organize families by congregation. Families should belong to a congregation by default (the church's main congregation) and be reassignable later, while churches need to create, list, and inspect their congregations. This follows existing tenant, API, error, persistence, and module-boundary conventions recorded in ADR-0002, ADR-0003, ADR-0004, ADR-0005, ADR-0006, ADR-0009, ADR-0010, ADR-0011, ADR-0013, ADR-0018, ADR-0020, ADR-0021, and ADR-0022.

## What Changes

- Add church-scoped congregation management endpoints: `POST /churches/congregation` (ADMIN), `GET /churches/congregation` (authenticated, ordered main first then name/id), and `GET /churches/congregation/{id}` (authenticated); creation assigns the church from the JWT, creates a non-main congregation with optional address, and ignores any `churchId` in the body.
- Expose a public organization-module lookup contract (`OrganizationFacade`), implemented internally by the `OrganizationFacadeService` facade, for other modules to resolve congregations scoped to a church, including the main congregation; no new cross-module event is introduced.
- Add `congregationId` to `PostFamilyDto`, `FamilyDto`, `FamilySummaryDto`, and the `membership.families` table. Family creation accepts an optional `congregationId`; when omitted it resolves the church's main congregation, and a supplied congregation must belong to the caller's church or the request returns 404.
- Add `PATCH /membership/families/{id}` accepting a required `name` and optional `congregationId` for basic family updates. Omitted `congregationId` remains unchanged; name is trimmed 3-200 characters and case-insensitively unique within the church excluding the family itself; congregation changes must reference a congregation in the caller's church; missing or invalid names return 400.
- Return `congregationId` in family detail and summary read models and keep the family roster and default search behavior unchanged.
- Add Flyway migration `membership/V5__add_family_congregation.sql` that backfills existing families with their church's main congregation, adds the non-null `congregation_id` column and index, and adds no cross-schema foreign key per ADR-0009.

### Non-goals

- No update, delete, rename, or main-congregation changes for congregations; only church creation creates the main congregation.
- No family address, wedding-date, or roster-person updates through the new family patch endpoint; only `name` and `congregationId` are patchable for now.
- No pagination, filtering, or user-defined sorting for the congregations list; the list is fixed-order and unpaged.
- No congregation filter or congregation name resolution in family search/read models beyond `congregationId`.
- No new cross-module event; organization lookups are synchronous through the public module contract.

## Capabilities

### New Capabilities

- `organization/congregations`: Church-scoped congregation creation, listing, and retrieval, including validation, optional address, audit fields, ordering, and cross-church 404 isolation.

### Modified Capabilities

- `membership/families`: Family creation accepts an optional congregation and defaults to the church's main congregation; family read models include `congregationId`; `PATCH /membership/families/{id}` updates basic details (`name`, `congregationId`); family schema adds `congregation_id`.

## Impact

- **Modules:** `organization` gains congregation management and the public `OrganizationFacade` contract with an internal `OrganizationFacadeService` facade; `membership` consumes the public contract from family creation/patch. Dependency direction remains `membership -> organization` with no new event and no cyclic dependency.
- **Database:** Flyway migration `membership/V5__add_family_congregation.sql` adds and backfills `membership.families.congregation_id` with a `NOT NULL` constraint and index; existing data relies on each church's main congregation. No new organization migration is required.
- **APIs:** New `/churches/congregation` endpoints; additive `congregationId` on family write/read models; new `PATCH /membership/families/{id}`. `GET`/`POST` family behaviors remain otherwise compatible except that creation now requires a resolvable congregation (main congregation for existing churches).
- **Security:** Congregation endpoints require JWT authentication; congregation creation requires `ADMIN` (ADR-0006); all congregation and family operations use `@OrganizationId` from the JWT (ADR-0004). Unknown or cross-church congregation IDs and family IDs return 404, never 403 (ADR-0005).
- **Tests/docs:** Add congregation unit, repository, integration, schema/OpenAPI, and module-boundary coverage; update family unit/integration/query-count/OpenAPI tests and request samples for `congregationId`, default main-congregation resolution, and PATCH behavior; update `docs/adr/README.md` known gaps if the new unpaged congregation list should be tracked.
