# ADR-0022: Organize capability internals by responsibility

- **Status:** Accepted
- **Date:** 2026-12-17
- **Deciders:** Church CRM team
- **Supersedes:** —
- **Superseded by:** —

## Context

ADR-0002 separates each module's public API (`{module}`) from its
implementation (`{module}.internal`) and allows subpackages to group
capabilities. Spring Modulith enforces the `.internal` boundary, but it does
not prescribe how implementation types inside a capability should be
organized.

As the capabilities grew, their implementation roots accumulated entities,
value objects, repositories, mappers, services, controllers, specifications,
typed exceptions, sort resolvers, constraint-violation resolvers, and
validation components. Placement became inconsistent: some exceptions and
resolvers sat at the capability root while others were already in support
subpackages. Without a written convention, future features would proliferate
package names and make documentation and code review reference different
locations for the same kind of type.

This ADR records the responsibility-based layout inside `.internal`. It
extends ADR-0002 and applies the placement rules used by ADR-0019 (sort
resolvers), ADR-0020 (constraint resolvers), and ADR-0021 (typed domain
exceptions).

## Decision

Organize each capability's implementation into a core root package plus
canonical responsibility subpackages. These packages are still implementation
types: the Spring Modulith module boundary remains `.internal`, not any nested
package.

### Capability root

Keep the capability's core lifecycle types together at
`{module}.internal[.{capability}]`:

- JPA entities, aggregates, and embedded value objects.
- Repositories.
- MapStruct mappers.
- Services.
- Controllers.
- Specifications.
- Small one-off converters and value objects that belong to the capability
  and do not yet form a cohesive group.

A module may place components directly at `{module}.internal` when it has no
capability split (for example `identity.internal`); `organization` uses
`organization.internal.church` and `organization.internal.congregation`, while
`membership` uses capability packages such as `membership.internal.people`,
`membership.internal.families`, and `membership.internal.statuses`.

### Module-level facade

When a capability-backed module exposes a public contract consumed by other
modules, keep the contract in `{module}/` and place its implementation at the
`{module}.internal` root as a thin facade, even when the module has capability
subpackages. Name the public contract `*Facade` and the internal implementation
`*FacadeService`; the implementation delegates to capability services and owns
no domain logic. Example: `organization.OrganizationFacade` is implemented by
`organization.internal.OrganizationFacadeService`, which delegates to
`organization.internal.congregation.CongregationService`.

Embedded value objects shared by sibling capabilities live with the capability
that owns their persisted model; sibling capabilities may import them within
`.internal`. For example, `organization.internal.congregation.Address` is the
congregation address value object also used by `ChurchMapper` during church
creation.

### Responsibility subpackages

Create the following subpackages inside the relevant capability root only when
they contain types:

- `.errors` — typed domain exceptions (ADR-0021), including typed
  `NotFoundException`/`ConflictException`/`ValidationException` subclasses and
  internal `RuntimeException` wrappers such as
  `KeycloakUserCreationException`. Use `errors`, not `exceptions` or `error`.
- `.resolvers` — sort resolvers and related sort-field definitions (ADR-0019)
  and `ConstraintViolationResolver` implementations (ADR-0020). Use
  `resolvers`, not `resolver`.
- `.validators` — custom Jakarta Bean Validation annotations and their
  `ConstraintValidator` implementations (for example `ValidSocialNetwork` and
  `SocialNetworkValidator`), plus pure service-level `ValidationRule`
  components evaluated by `ValidationRuleResolver` (for example
  `MissingFamilyIdRule` and `SocialNetworkRule`; ADR-0023). Use `validators`,
  not `validator` or `validation`.
- `.config` — capability/module configuration and configuration-properties
  classes, following the existing `identity.internal.config` precedent. Do not
  create a config class for convenience if plain Spring components suffice.

The layout is therefore:

```text
{module}/
├── {Dto}.java                         # public API
├── {SearchFilter}.java                # public API
└── internal/
    ├── {Entity}.java                  # capability root, when no capability split
    └── {capability}/
        ├── {Entity}.java              # core lifecycle types
        ├── {Entity}Repository.java
        ├── {Entity}Mapper.java
        ├── {Entity}Service.java
        ├── {Entity}Controller.java
        ├── {Entity}Specification.java
        ├── errors/
        │   ├── {Entity}NotFoundException.java
        │   ├── {Entity}NameAlreadyExistsException.java
        │   └── {Entity}ConflictException.java
        ├── resolvers/
        │   ├── {Entity}SortResolver.java
        │   └── {Entity}NameConflictResolver.java
        ├── validators/
        │   ├── Valid{Field}.java
        │   ├── {Field}Validator.java
        │   └── {Entity}Rule.java      # service ValidationRule (ADR-0023)
        └── config/                    # only when needed
```

- `[.{capability}]` is optional: modules without multiple capabilities keep
  their root at `{module}.internal` and add the same subpackages there (for
  example `organization.internal.church.errors`,
  `organization.internal.congregation.errors`, and
  `identity.internal.errors`).
- Create only the subpackages a capability actually needs; do not add empty
  placeholder packages.
- Do not create a separate subpackage for every individual class. Add a new
  recurring responsibility subpackage only when it groups multiple cohesive
  types and is documented here or in the backend skill.

### Visibility and references

- Cross-subpackage references use normal imports; Java visibility rules do not
  change. Public or package-private visibility inside the same package is still
  allowed where required by sibling internal subpackages, Spring, MapStruct,
  JPA, or tests (ADR-0002).
- Never expose a type under `.internal` (including `.internal.errors`,
  `.internal.resolvers`, and `.internal.validators`) as public module API
  unless a later cross-module contract explicitly promotes it.
- Tests stay in the nearest existing test package instead of mechanically
  mirroring every implementation subpackage. Sort-resolver tests follow the
  capability test package (for example
  `membership.internal.families.FamilySortResolverTest` and
  `membership.internal.people.PersonSortResolverTest`).

### Current applications

- `membership.internal.people`: core types at the root plus `errors`,
  `resolvers`, and `validators`.
- `membership.internal.families`: core types at the root plus `errors` and
  `resolvers`.
- `membership.internal.statuses`: core types at the root plus `errors` and
  `resolvers`.
- `organization.internal.church`: core types at the root plus `errors`.
- `organization.internal.congregation`: core types at the root plus `errors`.
- `organization.internal`: `OrganizationFacadeService` facade implementing the
  public `OrganizationFacade` contract and delegating to `CongregationService`.
- `identity.internal`: core types at the root plus `errors` and `config`.

### Application and migration

- New exceptions, sort/constraint resolvers, and validation components follow
  these subpackages immediately when added to a capability.
- Move an existing type when its package is already being changed for a
  feature, or as a focused refactor; do not mix broad import-only moves with
  behavior changes.
- Package moves inside `.internal` preserve component names, bean behavior,
  public API, and Spring Modulith boundaries. Compile and rerun affected unit
  and integration tests after moving packages.

## Consequences

### Positive

- The capability root stays focused on the core entity lifecycle and API
  entry points, making navigation and review faster.
- Exceptions, resolvers, and validators have predictable locations across
  modules, so templates, skills, tests, and ADRs can reference one convention.
- Cohesive capabilities remain vertical slices rather than being fragmented
  into technical layer packages.
- The convention fits inside the existing `.internal` boundary without new
  Spring Modulith named interfaces or public API types.

### Negative / trade-offs

- Package paths and imports become deeper, especially for exception and
  resolver types.
- Developers must remember which nested package to use; alternative names
  (`exceptions`, `resolver`, `validation`) are easy to introduce without a
  check.
- ArchUnit/Modulith does not enforce nested package placement, so this ADR and
  the backend skill rely on code review and convention.
- Moving existing classes updates imports and tests even though runtime
  behavior is unchanged.

### Risks and follow-ups

- Add an ArchUnit rule if nested-package drift appears, for example enforcing
  that typed exceptions live under `.errors` and resolvers under `.resolvers`.
- Update this ADR, `AGENTS.md`, and the backend skill together if a new
  recurring responsibility category is introduced.
- Keep tests in their existing capability test packages unless a focused test
  reorganization is intended; do not create mirror subpackages by reflex.

## Alternatives considered

- **Keep every implementation type flat in the capability root** — rejected:
  continued clutter and inconsistent placement as features grow.
- **Split capability internals by technical layer** (`entities/`,
  `repositories/`, `services/`, `controllers/` everywhere) — rejected:
  fragments a cohesive vertical slice and increases package hopping.
- **One subpackage per class or per type kind** — rejected: excessive
  depth/ceremony for small support types.
- **Move all implementation types to module-level layer packages** — rejected:
  loses capability cohesion and conflicts with the existing capability
  subpackage structure allowed by ADR-0002.
- **Enforce the layout with ArchUnit immediately** — deferred: a documented
  convention and review are sufficient initially; add a guard only if drift
  materializes.

## Implementation references

- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/PersonNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/InvalidMembershipStatusException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/resolvers/PersonSortResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/ValidSocialNetwork.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/SocialNetworkValidator.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/MissingFamilyIdRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/SocialNetworkRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/errors/FamilyNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/resolvers/FamilyNameConflictResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/resolvers/FamilySortResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/errors/MembershipStatusNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/resolvers/MembershipStatusCodeConflictResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/OrganizationFacade.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/OrganizationFacadeService.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/church/errors/ChurchNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/church/errors/ChurchHostnameAlreadyExistsException.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/congregation/errors/CongregationNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/congregation/errors/CongregationConflictException.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/errors/KeycloakUserCreationException.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/config/KeycloakConfig.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilySortResolverTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonSortResolverTest.java`
- `docs/adr/0019-paged-search-filtering-and-sorting.md`
- `docs/adr/0020-composable-constraint-violation-resolution.md`
- `docs/adr/0021-typed-domain-exceptions.md`
