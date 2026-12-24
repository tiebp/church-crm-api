# ADR-0021: Use typed domain exceptions for service-layer errors

- **Status:** Accepted
- **Date:** 2026-12-17
- **Deciders:** Church CRM team
- **Supersedes:** —
- **Superseded by:** —

## Context

The API maps project exceptions to RFC 9457 responses through a small base
exception hierarchy and `GlobalExceptionHandler` (ADR-0013). Existing
not-found errors already used top-level subclasses such as
`PersonNotFoundException` and `ChurchNotFoundException`, but most service
validation and conflict paths still constructed base exceptions with inline
strings, for example:

```java
throw new ValidationException(
        "Invalid date of birth",
        "dateOfBirth",
        "Date of birth cannot be in the future");
```

and:

```java
throw new ConflictException(
        "Family with this name already exists in this church",
        "name",
        dto.name());
```

That made throw sites noisy, spread API message/field knowledge across
services, duplicated messages between friendly pre-checks and
`ConstraintViolationResolver` implementations (ADR-0020), and forced tests to
assert messages or cache unrelated metadata. It also allowed raw
`RuntimeException` messages to leak into internal identity code.

The base types are still the right contract boundary: `GlobalExceptionHandler`
already routes subclasses by their base type, and services need to throw
unchecked exceptions. What was missing was a typed class per distinct domain
error that owns its fixed message and metadata.

## Decision

Represent each distinct service-layer domain error as a top-level typed
exception class in the owning capability's `.errors` subpackage (ADR-0022).

### Exception classes

- Put each class directly in `{module}.internal[.{capability}].errors` (for
  example `membership.internal.people.errors`,
  `membership.internal.families.errors`,
  `membership.internal.statuses.errors`, `organization.internal.church.errors`,
  `organization.internal.congregation.errors`, `identity.internal.errors`). These are implementation types, not public
  module API, unless a cross-module contract later requires them.
- Extend the base exception matching the HTTP semantics from ADR-0013:
  `ValidationException` for 400, `ConflictException` for 409,
  `NotFoundException` for 404, or `UnauthorizedException` for 401. Extend
  `RuntimeException` directly only for unhandled internal failures that should
  remain generic 500 responses, such as wrapping an external Keycloak failure.
- Do not introduce an extra abstract domain-exception layer or inheritance
  between domain exceptions. Each class extends its base exception directly.
- Constructors encapsulate fixed message, field, conflict-type, or
  conflict-value metadata. Dynamic values are passed as constructor arguments
  (for example `new FamilyNameAlreadyExistsException(dto.name())`). Do not
  expose message or metadata setters.
- Prefer no-argument constructors for fixed errors; add constructor overloads
  only for genuinely dynamic values, resource ids, or causes.
- Existing not-found subclasses (`PersonNotFoundException`,
  `FamilyNotFoundException`, `MembershipStatusNotFoundException`,
  `ChurchNotFoundException`) remain unchanged in behavior and constructors;
  they live in the same `.errors` subpackages and are the precedent for this
  pattern.

### Usage

- Services, `ConstraintViolationResolver` implementations,
  `ValidationRule` components (ADR-0023), and `ConflictSafeSave` fallbacks throw
  typed exception classes. Do not construct raw `ValidationException`,
  `ConflictException`, or `NotFoundException` with inline domain strings in
  services or resolvers.
- Reuse the same typed exception between an advisory pre-check and its
  constraint resolver so concurrent-race mapping and normal validation share
  one contract.
- Keep `GlobalExceptionHandler` and the base exception hierarchy unchanged;
  they continue to map subclasses by base type.
- Preserve existing HTTP status, ProblemDetail shape, field keys, conflict
  metadata, and human-readable messages when migrating a raw throw to a typed
  exception. Changing an error contract is a separate change.
- Tests assert the specific exception subtype and its field/conflict/resource
  metadata; integration tests continue to verify HTTP status and ProblemDetail
  shape.

### Current mappings

- People (`membership.internal.people.errors`):
  - `MissingFamilyIdException` → `ValidationException` (`familyId`).
  - `InvalidMembershipStatusException` → `ValidationException`
    (`membershipInfo.statusCode`).
  - `DateOfBirthInFutureException` → `ValidationException` (`dateOfBirth`).
  - `BaptismDateInFutureException`, `MembershipDateInFutureException`, and
    `FriendDateInFutureException` → `ValidationException`
    (`membershipInfo.baptismDate`, `membershipInfo.membershipDate`,
    `membershipInfo.friendDate`).
  - `InvalidSocialNetworkException` → `ValidationException`
    (`contactInfo.socialNetwork`).
- Families (`membership.internal.families.errors`):
  - `FamilyNameAlreadyExistsException(String name)` → `ConflictException`
    (`name`, `name`).
  - `FamilyConflictException` → `ConflictException` fallback.
- Membership statuses (`membership.internal.statuses.errors`):
  - `MembershipStatusCodeAlreadyExistsException(String code)` →
    `ConflictException` (`code`, `code`).
  - `MembershipStatusDefaultAlreadyExistsException` → `ConflictException`
    (`isDefault`, `true`).
  - `MembershipStatusConflictException` → `ConflictException` fallback.
- Church (`organization.internal.church.errors`):
  - `ChurchHostnameAlreadyExistsException(String hostname)` →
    `ConflictException` (`hostname`, `hostname`).
- Congregation (`organization.internal.congregation.errors`):
  - `CongregationNotFoundException(UUID id)` → `NotFoundException`
    (`Congregation`, id).
  - `CongregationConflictException` → `ConflictException` fallback.
- Identity (`identity.internal.errors`):
  - `UsernameAlreadyExistsException(String username)` → `ConflictException`
    (`username`, `username`).
  - `EmailAlreadyExistsException(String email)` → `ConflictException`
    (`email`, `email`).
  - `UserNotFoundException(UUID id)` → `NotFoundException` (`User`, id).
  - `KeycloakUserCreationException` → `RuntimeException` with constructors for
    an HTTP status or a cause; still returns a generic 500 response.

The cross-cutting `OrganizationIdArgumentResolver` still throws
`UnauthorizedException` directly for authentication/JWT claim errors. It is
outside the service-layer domain-exception pattern and can be typed separately
if callers need to distinguish those authentication failures.

## Consequences

### Positive

- Throw sites read as domain statements instead of carrying API message
  strings and field-name literals.
- Fixed messages and validation/conflict metadata live in one place per error
  and are reused by pre-checks and constraint resolvers.
- Tests can assert exact exception types and metadata without coupling to
  string formatting, and new error conditions are easy to distinguish in code.
- Subclasses automatically preserve RFC 9457 responses through the existing
  `GlobalExceptionHandler`; no handler branching is required.
- The pattern scales to small dynamic-value exceptions and to internal runtime
  wrappers without changing the base API exception hierarchy.

### Negative / trade-offs

- Each distinct error adds a small Java file and a naming decision.
- Nothing prevents a future service from constructing a raw base exception
  with inline strings again; this convention is currently enforced by review
  and tests rather than a compiler/ArchUnit rule.
- Many exception classes are no-arg wrappers around a single superclass call;
  callers must follow package placement and naming conventions to keep them
  discoverable.
- `KeycloakUserCreationException` still maps to the existing generic 500
  response, so it improves internal typing and diagnostics but not the client
  contract.

### Risks and follow-ups

- Add a typed exception class and unit assertions whenever a service or
  resolver introduces a new domain error.
- Consider an ArchUnit rule banning direct instantiation of `ValidationException`,
  `ConflictException`, and `NotFoundException` from service/resolver packages
  if inline-string throws reappear.
- Keep existing messages and metadata byte-for-byte during refactors unless a
  separate API contract change is intended.
- Type the cross-cutting authentication resolver exceptions separately if
  error-specific handling is needed there.

## Alternatives considered

- **Keep base exceptions with inline strings** — rejected: noisy throw sites,
  duplicated pre-check/resolver metadata, and tests coupled to messages.
- **Central message constants or a message catalog** — rejected: still throws
  the generic base type, loses per-error typing, and makes metadata assembly
  easy to diverge between call sites.
- **Static factory methods on base exceptions** — rejected: call sites still
  reference the base type and pass message/field strings; a class per error is
  clearer and directly testable.
- **Single generic domain exception with an error-code enum** — rejected:
  would require new handler/field conventions and loses the direct mapping to
  the existing RFC 9457 base hierarchy; per-error subclasses are idiomatic in
  this codebase.
- **Checked exception hierarchy** — rejected: project exceptions and
  `GlobalExceptionHandler` are runtime-based; checked exceptions would force
  throws clauses or wrapping without a client benefit.
- **One exception class per service** — rejected: different errors need
  distinct types for tests, resolvers, and future handling; the number of
  small classes is acceptable.

## Implementation references

- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/PersonNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/MissingFamilyIdException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/InvalidMembershipStatusException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/DateOfBirthInFutureException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/BaptismDateInFutureException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/MembershipDateInFutureException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/FriendDateInFutureException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/InvalidSocialNetworkException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/errors/FamilyNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/errors/FamilyNameAlreadyExistsException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/errors/FamilyConflictException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/errors/MembershipStatusNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/errors/MembershipStatusCodeAlreadyExistsException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/errors/MembershipStatusDefaultAlreadyExistsException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/errors/MembershipStatusConflictException.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/errors/ChurchNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/errors/ChurchHostnameAlreadyExistsException.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/errors/UsernameAlreadyExistsException.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/errors/EmailAlreadyExistsException.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/errors/UserNotFoundException.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/errors/KeycloakUserCreationException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/FamilyService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/MembershipStatusService.java`
- `src/main/java/org/churchcrm/churchcrmapi/organization/internal/IChurchService.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/IUserService.java`
- `src/main/java/org/churchcrm/churchcrmapi/identity/internal/IdentityService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/families/resolvers/FamilyNameConflictResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/resolvers/MembershipStatusCodeConflictResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/statuses/resolvers/MembershipStatusDefaultConflictResolver.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/PersonServiceTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/FamilyServiceTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/MembershipStatusServiceTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/identity/internal/UserServiceTest.java`
