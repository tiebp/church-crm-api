# ADR-0018: Separate write and read DTOs

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** Church CRM team
- **Supersedes:** —
- **Superseded by:** —

## Context

ADR-0011 established immutable record DTOs and MapStruct mapping, but the same
records currently serve both write requests and read responses. That coupling
mixes Jakarta validation and normalization with server-derived fields: a
membership write requires `statusCode` while a read also exposes `statusLabel`,
and a family write shares its address type with the response. As the API grows
detail and list reads, one record per resource makes each side harder to change
without breaking the other.

The system is a modular monolith with one PostgreSQL database. Introducing a
separate read store or event-sourced projections would be disproportionate.

## Decision

Separate the HTTP write and read contracts at the boundary:

- **Write requests** use `Post*` records (`PostFamilyDto`, `PostPersonDto`) and
  contain only client-supplied fields plus validation and normalization.
  `Patch*` records will follow the same rule when update endpoints exist.
- **Read responses** use plain resource names (`FamilyDto`, `PersonDto`) and
  contain server-derived fields, audit fields, and no write validation.
- **Nested value objects are split too** (`PostFamilyAddressDto` versus
  `FamilyAddressDto`, `PostPersonMembershipInfoDto` versus
  `PersonMembershipInfoDto`); identical fields today do not justify a shared
  type.
- **Read models are query-shaped.** A detail read may embed more data than a
  list read; list endpoints may return purpose-built projections such as
  `PersonListItemDto` instead of the detail record when the detail overfetches.
- **Creation returns the read model** and a `Location` header that resolves to
  the corresponding GET endpoint.
- **No full CQRS.** Writes and reads still use the same database and
  transactions. The separation is a contract decision, not an infrastructure
  split.

ADR-0011 remains in force for record immutability, MapStruct, and audit-field
flattening.

## Consequences

### Positive

- Write validation, normalization, and OpenAPI request schemas stop leaking
  into response schemas.
- Server-derived fields such as `statusLabel`, `familyName`, and audit fields
  have an unambiguous read-only home.
- Read models can be shaped per query without weakening write validation.
- Breaking contract changes are easier to reason about because each side
  evolves independently.

### Negative / trade-offs

- More record types and more mapper methods, including near-duplicate nested
  records.
- Write and read types can drift; tests must assert both directions.
- Existing contracts must migrate when touched, so the codebase will carry
  both conventions during the transition.
- Returns a read model from POST requires a read-side assembly path on create.

### Risks and follow-ups

- Avoid sharing nested records through inheritance or composition; that would
  reintroduce the coupling this ADR removes.
- Apply the convention to organization, identity, and membership-status
  contracts when they are next changed rather than as a broad refactor.
- Keep list projections in the module's public package only when they are part
  of the HTTP contract; otherwise keep them internal.

## Alternatives considered

- **Keep one record per resource** — rejected: write and read fields keep
  colliding, and `READ_ONLY` schema annotations do not prevent validation or
  serialization coupling.
- **Separate read service and database** — rejected: full CQRS is unnecessary
  for the current scale and would add consistency and operational cost.
- **JSON views or Jackson mix-ins over entities** — rejected: couples the wire
  format to persistence and bypasses compile-time mapping.
- **Return entities from controllers** — rejected: violates ADR-0011 and leaks
  persistence details.

## Implementation references

- `src/main/java/org/churchcrm/churchcrmapi/membership/PostFamilyDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PostFamilyAddressDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/FamilyDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/FamilyAddressDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PostPersonDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PostPersonNameDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PostPersonContactInfoDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PostPersonMembershipInfoDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonNameDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonContactInfoDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonMembershipInfoDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/FamilySummaryDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonListItemDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonListMembershipInfoDto.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/FamilySearchFilter.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/PersonSearchFilter.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilyMapper.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonMapper.java`
