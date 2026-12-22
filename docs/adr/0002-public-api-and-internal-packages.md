# ADR-0002: Separate public module API from `.internal` implementation

- **Status:** Accepted
- **Date:** 2026-11-16
- **Deciders:** Church CRM team
- **Supersedes:** —
- **Superseded by:** —

## Context

In a modular monolith, other modules must be able to use a module's contracts
without depending on its entities, repositories, or service implementations.
Without a clear convention, code from one module leaks into another, and the
module boundary becomes cosmetic.

Because all modules live in one Maven module, Java's compiler cannot prevent
one module from importing another module's implementation types. The intended
public surface must therefore be obvious by convention, and Spring Modulith
must enforce the boundary in tests and CI.

## Decision

Use a consistent two-level package layout per module:

- **`{module}/`** (root package) — the public API:
  - request/response DTOs and read models (`ChurchDto`, `PostFamilyDto`,
    `FamilySummaryDto`, `PersonListItemDto`, ...)
  - search/filter query records (`FamilySearchFilter`, `PersonSearchFilter`)
  - integration events (`ChurchCreated`, `UserCreated`)
  - named interfaces for shared contracts (`@NamedInterface`)
- **`{module}.internal/`** — the implementation:
  - JPA entities (`Church`, `Congregation`, `User`, `Address`)
  - repositories, services, mappers, controllers, exceptions
  - capability subpackages are allowed inside `.internal` (for example
    `membership.internal.families`, `membership.internal.people`)

Cross-cutting packages expose named interfaces so other modules can use only
the intended surface:

- `org.churchcrm.churchcrmapi.crosscutting.web` → `@NamedInterface("web")`
- `org.churchcrm.churchcrmapi.crosscutting.auditing` → `@NamedInterface("auditing")`

Spring Modulith treats `{module}.internal/` as inaccessible to other modules;
`ApplicationModules.verify()` fails the build when another module references
it. Inside `.internal`, Java visibility is not the module boundary: types may
be public when needed by sibling internal subpackages, Spring/MapStruct/JPA, or
tests. Use package-private only when it is convenient, not as a mandated rule
(existing examples include `UserService`, which is package-private behind
`IUserService`).

## Consequences

### Positive

- The public surface of each module is easy to find and review.
- Implementation can be refactored without breaking other modules.
- Spring Modulith can verify that modules only depend on allowed packages.
- DTOs and events are stable contracts; entities are not.

### Negative / trade-offs

- More packages and more indirection (interfaces plus implementations).
- The boundary protects other modules, but decomposition and visibility inside
  one module remain a review concern.
- Controllers living in `.internal` means they are implementation details, not
  reusable module API.

### Risks and follow-ups

- Cross-module isolation is enforced by `ApplicationModules.verify()` in
  `ChurchCrmApiApplicationTests`; it rejects dependencies from another module
  on `.internal`. ArchUnit remains focused on entity/controller design rules
  (ADR-0014).
- Do not move tests or add visibility laundering only to satisfy an outdated
  package-private expectation; follow the module boundary and this ADR.

## Alternatives considered

- **Everything public** — rejected: no boundary, encourages entity reuse.
- **One Maven module per bounded context** — deferred: strongest isolation but
  heavier build; the current layout allows this migration later.
- **Hexagonal ports and adapters per module** — partially adopted in spirit
  (interfaces such as `IChurchService`, `IUserService`), but not formalized as
  a port/adapter structure.

## Implementation references

- `src/main/java/org/churchcrm/churchcrmapi/organization/` — public DTOs/events
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/` — entities,
  `ChurchService`, `OrganizationController`, `ChurchMapper`
- `src/main/java/org/churchcrm/churchcrmapi/identity/` — public DTOs/events
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/` — `User`,
  `UserService`, `UserController`, `UserMapper`
- `src/main/java/org/churchcrm/churchcrmapi/membership/` — public DTOs, search
  filters, and list read models
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/` — capability
  subpackages (`families`, `people`, `statuses`)
- `src/test/java/org/churchcrm/churchcrmapi/ChurchCrmApiApplicationTests.java`
  — `ApplicationModules.verify()`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/package-info.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/auditing/package-info.java`
