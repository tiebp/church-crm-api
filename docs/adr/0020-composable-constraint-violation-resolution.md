# ADR-0020: Resolve database constraint violations through typed resolvers

- **Status:** Accepted
- **Date:** 2026-12-17
- **Deciders:** Church CRM team
- **Supersedes:** —
- **Superseded by:** —

## Context

Flyway migrations define uniqueness and partial-unique business rules in
PostgreSQL (ADR-0009), for example one family name per church, one membership
status code per church, and at most one default membership status per church.
Services run friendly pre-checks before saving, but those checks are advisory:
two concurrent requests can both pass a pre-check and one request then fails at
flush time with `DataIntegrityViolationException`.

Several membership services handled that race by catching
`DataIntegrityViolationException`, inspecting
`getMostSpecificCause().getMessage()` for hard-coded index names, and throwing
a `ConflictException` with the conflicting field and value. The logic worked,
but it duplicated the save/catch/mapping block in each service, put database
index details inside services, and was awkward to extend when one write DTO
could violate more than one constraint (for example membership status code and
single-default constraints on the same `create` call).

The API maps project exceptions to RFC 9457 responses through the base
exception hierarchy and `GlobalExceptionHandler` (ADR-0013). All current base
exceptions are runtime exceptions.

## Decision

Map flush-time database constraint violations through composable, typed
resolvers instead of service-local SQL message parsing.

### Resolver contract

- Define `ConstraintViolationResolver<D>` in `crosscutting.web` with:

  ```java
  Optional<RuntimeException> mapConstraintViolation(
      DataIntegrityViolationException ex, D dto);
  ```

- Create one `@Component` resolver per write-DTO constraint in the owning
  capability's `.resolvers` subpackage
  (`{module}.internal[.{capability}].resolvers`, ADR-0022). Multiple resolvers
  may target the same DTO type. A resolver returns the mapped base API
  exception when the violation matches its constraint, or `Optional.empty()`
  otherwise.
- Each resolver owns its constraint/index name constant and its
  `getMostSpecificCause().getMessage()` matching. It does not query
  repositories, perform business pre-checks, or mutate state.
- Return `RuntimeException` rather than `Exception`: all project base
  exceptions are runtime exceptions and checked root exceptions are not
  supported. If a checked root exception is introduced later, widen the
  contract then.
- Resolver implementations target `Optional<RuntimeException>` directly, not
  a new parallel exception hierarchy.

### Resolver chain

- Provide `ConstraintViolationExceptionResolver.resolve(ex, dto, resolvers)` as
  a stateless utility. It iterates the typed resolver list and returns the
  first non-empty result; an unmatched violation returns `Optional.empty()`.
- First match wins. Constraint predicates must be disjoint for a DTO, or
  resolvers must be explicitly ordered with `@Order` if predicates can overlap.

### Save helper and service integration

- Provide `ConflictSafeSave.saveAndFlush(save, dto, resolvers, fallback)`.
  It invokes the supplied save operation; on
  `DataIntegrityViolationException` it resolves the violation through the
  chain and throws the resolved exception, or throws the pre-built fallback
  `RuntimeException` when no resolver matches. Other exceptions propagate
  unchanged.
- Services inject `List<ConstraintViolationResolver<WriteDto>>` through
  constructor injection (`@RequiredArgsConstructor`), call
  `ConflictSafeSave.saveAndFlush(() -> repository.saveAndFlush(entity), dto,
  conflictResolvers, fallback)`, and use the returned saved entity for logging
  and DTO mapping. `saveAndFlush` is required so constraint failures surface
  during this save call instead of at transaction commit.
- Keep service pre-checks before saving for early, friendly conflicts. The
  resolver helper handles races and any other flush-time violations.
- Pass a service-specific typed `RuntimeException` fallback at the call site
  (for example `new FamilyConflictException()`, ADR-0021) rather than a message
  string. Do not introduce an abstract base service or template-method save
  wrapper; composition and static helpers are sufficient.

### Current mappings

- `FamilyNameConflictResolver` (in
  `membership.internal.families.resolvers`) maps
  `idx_families_unique_name_per_church` to a typed
  `FamilyNameAlreadyExistsException` (a `ConflictException` subclass) with
  conflict type `name` and value `dto.name()`.
- `MembershipStatusCodeConflictResolver` and
  `MembershipStatusDefaultConflictResolver` (in
  `membership.internal.statuses.resolvers`) map
  `idx_membership_statuses_unique_code_per_church` and
  `idx_membership_statuses_one_default_per_church` to typed
  `MembershipStatusCodeAlreadyExistsException` and
  `MembershipStatusDefaultAlreadyExistsException` (both `ConflictException`
  subclasses) with conflict type/value `code`/`dto.code()` and
  `isDefault`/`true`, respectively.
- `FamilyService` and `MembershipStatusService` use the helper as reference
  integrations.

## Consequences

### Positive

- Services do not parse database error messages or carry index names.
- Adding a new constraint mapping means adding one resolver component and its
  unit tests; existing services need no new branching when the DTO type
  already has the resolver list injected.
- A single write DTO can compose multiple constraints (membership status code
  and single-default), while unmapped violations still return a safe 409
  conflict instead of leaking a raw database error.
- Resolution, ordering, and fallback behavior are unit-testable in isolation
  (`ConstraintViolationExceptionResolverTest`, `ConflictSafeSaveTest`) and at
  service level (`FamilyServiceTest`, `MembershipStatusServiceTest`).
- The save-and-flush flow addresses check-then-act races while preserving
  existing pre-check validation and 409 ProblemDetail responses (ADR-0013).

### Negative / trade-offs

- Each constraint adds a small component and tests.
- Matching depends on PostgreSQL error message text and exact index names.
  Renaming an index or changing database error wording without updating its
  resolver test can silently fall through to the generic fallback.
- First-match semantics mean overlapping resolver predicates can hide later
  mappings unless disjointness or explicit ordering is maintained.
- The fallback exception is constructed before the save and carries no
  `DataIntegrityViolationException` cause, so unknown constraint failures lose
  the original SQL cause in the thrown exception. Resolvers can add the cause
  to their mapped exception if diagnostics require it; otherwise logs must
  preserve enough context.
- The helper covers `DataIntegrityViolationException` only and must be adopted
  explicitly by each write path; other persistence helpers or batch writes do
  not automatically use it.

### Risks and follow-ups

- Add a resolver and matching test whenever a migration adds a business
  constraint that can surface as a concurrent write conflict.
- Keep resolver matching predicates disjoint, or annotate overlapped resolvers
  with `@Order`.
- Consider inspecting SQLState/constraint metadata instead of message text if
  database error-text coupling becomes a maintenance problem.
- Widen `RuntimeException` to `Exception` only if a checked root exception is
  introduced to the API error hierarchy.
- Consider an ArchUnit/test guard if write services start catching
  `DataIntegrityViolationException` directly again.

## Alternatives considered

- **Keep `mapConstraintViolation` inside each service** — rejected: duplicates
  save/catch/message parsing, leaks index names into services, and becomes
  unwieldy for multiple constraints on one DTO.
- **Abstract base service with template-method save** — rejected: adds
  inheritance and generic coupling for a small wrapper; services have
  different dependencies and multiple write operations. Composition with a
  static helper is simpler and matches the codebase preference for
  composition.
- **Map all `DataIntegrityViolationException` globally in
  `GlobalExceptionHandler`** — rejected: cannot attach write-DTO-specific
  conflict field/value details and risks exposing or misclassifying internal
  database constraints; module-specific resolvers produce better 409
  responses.
- **Pass a fallback message `String` to the helper** — rejected: restricts
  callers to one exception type; pass a ready `RuntimeException` so services
  keep control of the API exception.
- **Return `Optional<Exception>` from resolvers** — rejected: all base
  exceptions are runtime (ADR-0013); accepting checked exceptions would force
  throws clauses or wrapping for no current use case.
- **Return all matching exceptions or accumulate violations** — rejected: one
  database statement fails on one constraint and the first matching resolver
  is sufficient; multiple simultaneous constraint failures are not a practical
  API contract here.

## Implementation references

- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/ConstraintViolationResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/ConstraintViolationExceptionResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/ConflictSafeSave.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/resolvers/FamilyNameConflictResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilyService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/resolvers/MembershipStatusCodeConflictResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/resolvers/MembershipStatusDefaultConflictResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/MembershipStatusService.java`
- `src/test/java/org/churchcrm/churchcrmapi/crosscutting/web/ConstraintViolationExceptionResolverTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/crosscutting/web/ConflictSafeSaveTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/FamilyServiceTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/MembershipStatusServiceTest.java`
