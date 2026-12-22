# ADR-0023: Aggregate service validation errors from ordered rules

- **Status:** Accepted
- **Date:** 2026-12-22
- **Deciders:** Church CRM team
- **Supersedes:** —
- **Superseded by:** —

## Context

Write endpoints use Jakarta Bean Validation on immutable write DTOs for
request-shape checks such as required fields, string sizes, and accepted date
formats. Those annotations cannot express every service-level or cross-field
business rule cleanly, and they do not run when a service is called directly
from another internal component.

`PersonService.create` accumulated the remaining checks in private methods:
missing `familyId`, future dates inside optional `membershipInfo`, and invalid
social-network entries. The checks had to read several nested DTO fields, throw
typed domain exceptions (ADR-0021), and run in a defined order. Keeping them
inside the service made the create workflow harder to read, could not reuse
individual rules, and forced tests to exercise each rule through Spring wiring
and mocked repositories.

A small composition mechanism was needed for service-level validation that
returns the same typed domain exceptions as the rest of the service layer.
Candidates ranged from moving more checks into Bean Validation annotations to a
generic rule engine with repository access and aggregated errors.

Fail-fast evaluation was the initial implementation, but it forces clients to
fix one independent field, resubmit, and discover the next one. Most rules are
pure and independent, so returning all field-level failures in one 400 response
is both safe and more useful.

## Decision

Use ordered `ValidationRule<T>` components with a static
`ValidationRuleResolver` that offers explicit fail-fast and aggregate
evaluation methods.

### Core contract

- Define `ValidationRule<T>` as a functional interface in
  `org.churchcrm.churchcrmapi.crosscutting.web` with one method:
  `Optional<? extends ValidationException> validate(T target)`.
- Return `Optional<? extends ValidationException>` rather than
  `Optional<RuntimeException>`. The return type guarantees that rules only
  return HTTP 400 validation failures while preserving concrete typed
  exceptions. Unexpected runtime failures must be thrown directly, not
  returned.
- A rule evaluates one target DTO and returns empty when the input is valid or
  one typed validation exception representing its failure. Rules do not
  aggregate errors themselves; aggregation belongs to the resolver.
- Implement `ValidationRuleResolver` as a final utility class in
  `crosscutting.web`, following `ConflictSafeSave` and
  `ConstraintViolationExceptionResolver`. It exposes two explicit methods that
  evaluate rules in list order:
  - `validateFailFast(T target, List<? extends ValidationRule<T>> rules)`
    throws the first returned exception and stops evaluating later rules. Use
    it when rule precedence or a dependent check requires stopping.
  - `validateAggregated(T target, List<? extends ValidationRule<T>> rules)`
    evaluates every rule and collects field-level `ValidationException`
    failures. Use it when independent field errors should be returned together.
- In aggregated mode, if exactly one field-level validation failure is
  collected, rethrow that typed exception unchanged. This preserves existing
  exception-specific handlers, field keys, and single-error responses.
- In aggregated mode, if multiple field-level validation failures are
  collected, throw `AggregateValidationException`, which extends
  `ValidationException` and carries an ordered `List<ValidationError>` of
  `{field, message}` entries.
- In aggregated mode, validation exceptions without field errors fail fast
  and stop rule evaluation; they represent non-field failures and must not be
  folded into an empty aggregate. Unexpected runtime exceptions thrown by a
  rule propagate immediately. In fail-fast mode, every returned validation
  exception is thrown unchanged.

### Response contract

- Preserve the existing `fieldErrors` ProblemDetail property (ADR-0013). It
  remains a map of field name to the first error message for that field.
- When more than one field-level error is present, add an `errors` array to
  the ProblemDetail with entries `{"field": "...", "message": "..."}` in rule
  evaluation order.
- The `errors` array preserves duplicate field names and full message order;
  `fieldErrors` remains available for existing clients that expect a map.
- Single-error responses keep the existing shape and do not add `errors`.
- A request that violates service rules returns the aggregated 400 before
  service lookups, seeding, or persistence run. A request with valid rules but
  an unknown family or inactive status still returns the normal 404/400 domain
  error from the service lookup.

### Rule components

- Implement each rule as a Spring `@Component` in the owning capability's
  `.validators` subpackage (ADR-0022), alongside custom Bean Validation
  annotations and `ConstraintValidator` implementations. Domain rules are an
  additional `.validators` category: service-level rules that compose typed
  exceptions and are evaluated by `ValidationRuleResolver`.
- Target one write DTO, such as `ValidationRule<PostPersonDto>`. Keep rules
  pure: read DTO fields and return a new typed exception from the capability's
  `.errors` subpackage (ADR-0021). Rules must not query repositories, load
  entities, call other services, start transactions, mutate the DTO, or log
  sensitive payloads.
- Set ordering with class-level `@Order`. Spring injects ordered lists, so the
  order is visible at the rule class and is preserved by constructor injection.
  Choose gaps in the order values (for example 0, 100, 200) so later rules can
  be inserted without renumbering. Rule order defines the order of aggregated
  errors.
- Keep existence, uniqueness, active-status, and tenant-ownership lookups in
  the service. A missing or cross-church target family or an unknown status is
  still resolved by the service and returns its normal 404/400 domain error.
- Retain Jakarta Bean Validation annotations on write DTOs for request
  bind-time validation. Service rules cover cross-field, conditional nested-DTO,
  and domain conditions that would otherwise be buried in service methods.

### Service integration

- Inject `List<ValidationRule<PostPersonDto>>` through the service constructor
  (Lombok `@RequiredArgsConstructor` or an explicit constructor). Do not inject
  an untyped `List`, a generic registry, a service locator, or an
  `ApplicationContext`.
- Call `ValidationRuleResolver.validateAggregated(dto, validationRules)` when
  the endpoint should return all independent field errors, or
  `validateFailFast(dto, validationRules)` when only the first failure is
  appropriate, before side effects, seeding, database lookups, or persistence.
  Invalid input should fail before repository work runs. The people service
  uses aggregated evaluation.
- Preserve rule precedence while migrating. Current people order is
  `MissingFamilyIdRule` (0), `DateOfBirthNotInFutureRule` (100),
  `BaptismDateNotInFutureRule` (200), `MembershipDateNotInFutureRule` (300),
  `FriendDateNotInFutureRule` (400), and `SocialNetworkRule` (500). Rule order
  determines both error ordering and the first entry in `fieldErrors`.
- Existing typed exceptions own all messages, field keys, and metadata
  (ADR-0021). Rules return those exceptions unchanged; do not catch or
  translate them into generic `ValidationException` instances.

## Consequences

### Positive

- Service create/update workflows read as orchestration: validate input, perform
  lookups, persist, and map. Individual rules are small, named, and unit-testable
  without mocks.
- Independent field errors are returned in one response, avoiding iterative
  fix-and-resubmit cycles for forms with several invalid fields.
- Rule ordering is explicit in `@Order` and enforced by tests, while Spring
  composition keeps services independent of a rule registry.
- Rules reuse the typed domain-exception contract (ADR-0021) and produce the
  same HTTP status, ProblemDetail shape, and field keys as the former private
  checks.
- The existing `fieldErrors` map remains valid; `errors` adds ordered,
  duplicate-preserving detail for clients that need it.
- Purity keeps rules deterministic and prevents accidental repository calls or
  nested validation loops.

### Negative / trade-offs

- Each rule is an extra class and bean; a DTO with many independent checks adds
  startup bean metadata and constructor-list wiring.
- Aggregated responses are larger and may duplicate the first message per field
  in both `fieldErrors` and `errors`.
- Callers must choose fail-fast or aggregated evaluation explicitly; the wrong
  choice changes client behavior and error ordering.
- Non-validation failures still fail fast in aggregated mode, so a request can
  require another round trip after rule errors are fixed and service lookups
  run.
- Spring injects all `ValidationRule<Dto>` beans into every service that asks
  for that DTO type. Rules intended for a different service must target a
  different DTO or be scoped carefully.
- Package placement relies on convention (ADR-0022); neither Spring Modulith
  nor ArchUnit enforces that rules live only in `.validators` or that they
  remain repository-free.

### Risks and follow-ups

- Add unit tests for each new rule, resolver fail-fast and aggregation
  behavior, and multi-error ProblemDetail responses; service tests assert that
  no repository work occurs for invalid input.
- Update this ADR, AGENTS.md, the backend skill, and OpenSpec context if
  aggregation semantics or context-aware rules are introduced.
- If rule editing starts mixing lookups or mutable state, add a review guard or
  ArchUnit rule banning repository/service dependencies from `.validators`
  rule classes.

## Alternatives considered

- **Keep private validation methods in each service** — rejected: rules remain
  hidden inside orchestration methods, cannot be composed or tested in isolation,
  and duplicate nested-DTO checks as more write endpoints appear.
- **Put every check in Jakarta Bean Validation annotations** — rejected: Bean
  Validation lacks clean support for cross-field and conditional nested DTO
  rules, and annotations cannot construct project-specific typed exceptions
  with field/conflict metadata. Keep annotations for request-shape checks.
- **Generic validator engine with repositories/context** — rejected: turns rules
  into hidden services, makes side effects and query ordering opaque, and
  duplicates existence/status checks that belong in service orchestration.
- **Return `Optional<Exception>` or rule-specific exception types** — rejected:
  forces checked-exception handling or multiple resolver overloads while the
  project exception hierarchy is runtime-based (ADR-0021).
- **Return `Optional<RuntimeException>`** — rejected: allows rules to return
  non-validation domain failures that cannot be aggregated as 400 field
  errors. Narrowing to `Optional<? extends ValidationException>` enforces the
  validation-only contract at compile time.
- **Expose only fail-fast evaluation** — rejected: clients must resubmit once
  per independent invalid field, and pure rules can safely be evaluated to
  completion.
- **Expose only aggregated evaluation** — rejected: some callers need rule
  precedence or dependent checks to stop at the first failure. Keep both
  methods explicit so each service chooses the appropriate contract.
- **Replace `fieldErrors` with a field-to-array map** — rejected: breaks the
  existing ProblemDetail contract and clients that expect string values.
- **Add a per-rule aggregation flag** — rejected for now: all current service
  rules are independent field validations; fieldless failures fail fast, thrown
  runtime exceptions propagate, and callers can choose `validateFailFast(...)`
  when precedence matters. Introduce a marker only when a concrete dependent-rule
  case appears.
- **Annotate rules with a custom annotation and scan with reflection** —
  rejected: Spring `@Component` plus `@Order` and constructor-injected lists
  already provide explicit, testable ordering without custom infrastructure.

## Implementation references

- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/ValidationRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/ValidationRuleResolver.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/ValidationException.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/AggregateValidationException.java`
- `src/main/java/org/churchcrm/churchcrmapi/crosscutting/web/ValidationError.java`
- `src/test/java/org/churchcrm/churchcrmapi/crosscutting/web/ValidationRuleResolverTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonValidationRulesTest.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/PersonService.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/MissingFamilyIdRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/DateOfBirthNotInFutureRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/BaptismDateNotInFutureRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/MembershipDateNotInFutureRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/FriendDateNotInFutureRule.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/validators/SocialNetworkRule.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/PersonServiceTest.java`
- `src/test/java/org/churchcrm/churchcrmapi/membership/internal/PersonControllerIntegrationTest.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/MissingFamilyIdException.java`
- `src/main/java/org/churchcrm/churchcrmapi/membership/internal/people/errors/InvalidSocialNetworkException.java`
- `docs/adr/0013-rfc9457-problem-details.md`
- `docs/adr/0021-typed-domain-exceptions.md`
- `docs/adr/0022-organize-capability-internals-by-responsibility.md`
