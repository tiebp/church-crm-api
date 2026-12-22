
# AGENTS.md - AI Code Generation Guide

**Purpose**: This file helps AI agents generate code that follows the Church CRM architectural patterns and rules.

**Last Updated**: 2026-12-22
**Version**: 1.6

---

## 🛠️ Serena MCP Tools (REQUIRED)

**All file operations MUST use Serena MCP tools only.**

### Essential Serena Tools
| Tool | Purpose | Example |
|------|---------|---------|
| `serena_read_file` | Read file contents | Read existing code |
| `serena_create_text_file` | Create new files | New entities, DTOs, etc. |
| `serena_replace_content` | Edit existing files | Modify templates |
| `serena_find_file` | Find files by pattern | Locate existing implementations |
| `serena_search_for_pattern` | Search code | Find patterns across codebase |
| `serena_execute_shell_command` | Run commands | Compile, test, Maven commands |
| `serena_get_symbols_overview` | Analyze file structure | Understand code layout |

### Usage Rules
- ✅ **ALWAYS** use `serena_read_file` before editing files
- ✅ **ALWAYS** use `serena_create_text_file` for new files
- ✅ **ALWAYS** use `serena_replace_content` for existing file edits
- ✅ **ALWAYS** use `serena_execute_shell_command` for Maven commands
- ❌ **NEVER** use legacy tools: Read, Write, Edit, Glob, Grep, Bash

### Example Workflow
```bash
# Find existing entity pattern
serena_find_file "*Entity.java" "src"

# Read existing entity for reference
serena_read_file "src/main/java/.../Church.java"

# Create new entity using template
serena_create_text_file "src/main/java/.../Product.java" "entity_template_content"

# Compile and test
serena_execute_shell_command "./mvnw clean compile"
serena_execute_shell_command "./mvnw test -Dtest=ArchitectureTest,ChurchCrmApiApplicationTests"
```

---

## 🤖 How to Use This File

When generating code for this project, **always**:
1. Read this file first to understand patterns
2. Read `docs/adr/README.md` and the relevant ADR(s) for the change
3. Load `.agents/skills/church-crm-backend/SKILL.md` for project-specific
   backend conventions and overrides of pinned upstream skills
4. **Use Serena MCP tools ONLY** - all file operations must use Serena tools
5. Follow the templates provided
6. Run ArchUnit tests after generating code
7. Ensure all 8 ArchUnit rules and `ApplicationModules.verify()` pass

---

## 📋 Quick Reference Checklist

Before generating any code, verify:

- [ ] Entity has `@Id UUID id`
- [ ] Entity has `@Embedded Audit audit`
- [ ] Entity has `@EntityListeners(AuditingEntityListener.class)`
- [ ] Entity extends **nothing** (no inheritance)
- [ ] Controller methods return `ResponseEntity<T>`
- [ ] `@OrganizationId` parameters use `UUID` type
- [ ] DTOs are immutable `record` types
- [ ] Write DTOs (`Post*`/`Patch*`) are separate from read DTOs; read models
      are query-shaped (ADR-0018)
- [ ] Paged search/list endpoints follow ADR-0019 (`PageResponse`, filter
      record, `SortResolver` whitelist, default `audit.updatedAt,asc`)
- [ ] Database constraint violations mapped via typed
      `ConstraintViolationResolver` + `ConflictSafeSave` (ADR-0020)
- [ ] Service-layer errors use typed exception subclasses with encapsulated
      messages/metadata; no raw base exception constructors with inline
      strings (ADR-0021)
- [ ] Service-level validation uses ordered pure `ValidationRule<WriteDto>`
      components in `.validators` and
      `ValidationRuleResolver.validateAggregated(...)` before
      side effects/lookups; field-level 400 errors aggregate (ADR-0023)
- [ ] Internal types use responsibility subpackages: exceptions in `.errors`,
      sort/constraint resolvers in `.resolvers`, validation components in
      `.validators`; core lifecycle types stay at the capability root
      (ADR-0022)
- [ ] Exceptions extend base exception types
- [ ] MapStruct mapper for entity ↔ DTO conversion
- [ ] OpenAPI annotations on endpoints

---

## 🧭 Project-Owned Backend Skill

Before generating code, read
[`.agents/skills/church-crm-backend/SKILL.md`](.agents/skills/church-crm-backend/SKILL.md).
It records project-specific conventions and overrides conflicting generic
guidance from pinned upstream skills (`java-springboot`, `jpa-patterns`,
`modular-monolith`, `java-junit`). Precedence is: current code precedent >
ADRs in `docs/adr/` > project skill > pinned generic skills. Do not edit
skills listed in `skills-lock.json`.

---

## 🏗️ Code Generation Templates

### Template 1: Creating a New Entity

```java
package org.churchcrm.churchcrmapi.{module}.internal;

import jakarta.persistence.*;
import lombok.*;
import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.util.UUID;

/**
 * {Entity description}
 * 
 * ArchUnit Rules:
 * - Rule #1: Has @Embedded Audit field
 * - Rule #2: Uses UUID for @Id
 * - Rule #4: No inheritance (extends nothing)
 * - Rule #6: Has @EntityListeners(AuditingEntityListener.class)
 */
@Entity
@Table(schema = "{schema}", name = "{table_name}")
@EntityListeners(AuditingEntityListener.class)  // ← REQUIRED for Rule #6
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class {EntityName} {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;  // ← REQUIRED: Rule #2 (must be UUID)

    @Embedded
    private Audit audit;  // ← REQUIRED: Rule #1 (must be named "audit")

    // Domain fields below
    @Column(nullable = false)
    private String name;

    // Relationships
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private ParentEntity parent;
}
```

**Key Rules**:
- ✅ No `extends` (Rule #4)
- ✅ UUID `@Id` (Rule #2)
- ✅ `@Embedded Audit audit` (Rule #1)
- ✅ `@EntityListeners(AuditingEntityListener.class)` (Rule #6)
- ✅ Audit field named exactly `audit` (Rule #5)

---

### Template 2: Creating a DTO

```java
package org.churchcrm.churchcrmapi.{module};

import java.time.Instant;
import java.util.UUID;

/**
 * Detail DTO for {Entity}.
 * Immutable record type for single-resource API responses.
 */
public record {Entity}Dto(
    UUID id,
    String name,
    // ... domain fields
    String createdBy,
    Instant createdAt,
    String updatedBy,
    Instant updatedAt
) {}

/**
 * Query-shaped list read model.
 * Omit audit fields, collections, and heavy or sensitive fields.
 */
public record {Entity}SummaryDto(
    UUID id,
    String name
) {}

/**
 * Search/list filter bound from query parameters.
 * Null or blank optional values mean "no filter".
 */
public record {Entity}SearchFilter(
    @Schema(description = "Optional case-insensitive name fragment")
    String name
) {}

/**
 * DTO for creating {Entity}.
 * No id or audit fields (server-generated).
 * Address fields are optional - provide null for no address.
 */
public record Post{Entity}Dto(
    @NotBlank String name,
    // ... other required fields
    AddressDto address  // Optional - null allowed
) {}

/**
 * DTO for updating {Entity}.
 * Optional fields as needed.
 */
public record Patch{Entity}Dto(
    String name
    // ... updatable fields only
) {}
```

**Key Rules**:
- ✅ Immutable `record` types
- ✅ Include audit fields in detail response DTOs; omit them from list read models
- ✅ Write DTOs (`Post*`/`Patch*`) are separate from read DTOs/read models
  (ADR-0018)
- ✅ No id/audit fields in Post/Patch DTOs
- ✅ Address fields are optional - provide null for no address
- ✅ Use @NotBlank, @Size, @Email for validation
- ✅ Package: root module package (public API)

---

### Template 3: Creating a MapStruct Mapper

```java
package org.churchcrm.churchcrmapi.{module}.internal;

import org.churchcrm.churchcrmapi.{module}.{Entity}Dto;
import org.churchcrm.churchcrmapi.{module}.Post{Entity}Dto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for {Entity}.
 */
@Mapper(componentModel = "spring")
public interface {Entity}Mapper {

    /**
     * Converts entity to DTO.
     * Automatically maps audit fields (createdAt, updatedAt, etc.)
     */
    {Entity}Dto toDto({Entity} entity);

    /**
     * Converts entity to the list read model.
     * Omit audit fields, collections, and heavy fields.
     */
    {Entity}SummaryDto toSummary({Entity} entity);

    /**
     * Converts Post DTO to entity.
     * Ignores id and audit (auto-generated).
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "audit", ignore = true)
    {Entity} toEntity(Post{Entity}Dto dto);
}
```

**Key Rules**:
- ✅ `componentModel = "spring"` for dependency injection
- ✅ Ignore `id` and `audit` in create mappings
- ✅ Keep list mappings query-shaped; do not map heavy collections
- ✅ Package: `{module}.internal` (not public API)

---

### Template 4: Creating a Repository

```java
package org.churchcrm.churchcrmapi.{module}.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for {Entity}.
 * Internal to the module.
 */
@Repository
public interface {Entity}Repository
        extends JpaRepository<{Entity}, UUID>, JpaSpecificationExecutor<{Entity}> {

    // Query methods follow Spring Data JPA naming conventions
    Optional<{Entity}> findByName(String name);
    
    boolean existsByName(String name);
    
    List<{Entity}> findByParentId(UUID parentId);
}
```

**Key Rules**:
- ✅ Extends `JpaRepository<Entity, UUID>` and `JpaSpecificationExecutor<Entity>`
- ✅ Public inside `{module}.internal` is allowed for sibling internal
  subpackages/Spring/tests; cross-module access is blocked by Spring Modulith
  (`ApplicationModules.verify()`, ADR-0002)
- ✅ Package: `{module}.internal`
- ✅ Use Spring Data JPA query methods; add `@EntityGraph` on paged
  `findAll(Specification, Pageable)` overrides when rows need to-one
  associations (ADR-0019)

**File Creation**:
Use `serena_create_text_file` with the template content, replacing placeholders with actual names.

---

### Template 5: Creating a Service

```java
package org.churchcrm.churchcrmapi.{module}.internal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.{module}.{Entity}Dto;
import org.churchcrm.churchcrmapi.{module}.Post{Entity}Dto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Service for {Entity} operations.
 * Internal to the module.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class {Entity}Service {

    private final {Entity}Repository repository;
    private final {Entity}Mapper mapper;

    /**
     * Get entity by id with organization scope.
     * Returns 404 if not found or unauthorized.
     */
    public {Entity}Dto getById(UUID id, UUID organizationId) {
        {Entity} entity = repository.findById(id)
            .orElseThrow(() -> new {Entity}NotFoundException(id));
        
        // Security: verify organization match
        if (!entity.getOrganizationId().equals(organizationId)) {
            throw new {Entity}NotFoundException(id);  // 404, not 403
        }
        
        return mapper.toDto(entity);
    }

    /**
     * Create new entity.
     */
    @Transactional
    public {Entity}Dto create(Post{Entity}Dto dto, UUID organizationId) {
        // Validation - check uniqueness constraints
        if (repository.existsByName(dto.name())) {
            throw new {Entity}NameAlreadyExistsException(dto.name());
        }

        // Create entity
        {Entity} entity = mapper.toEntity(dto);
        entity.setOrganizationId(organizationId);

        entity = repository.save(entity);

        log.info("Created {Entity}: id={}, name={}", entity.getId(), entity.getName());

        return mapper.toDto(entity);
    }

    /**
     * Delete entity.
     */
    @Transactional
    public void delete(UUID id, UUID organizationId) {
        {Entity} entity = repository.findById(id)
            .orElseThrow(() -> new {Entity}NotFoundException(id));
        
        // Security check
        if (!entity.getOrganizationId().equals(organizationId)) {
            throw new {Entity}NotFoundException(id);
        }
        
        repository.delete(entity);
        log.info("Deleted {Entity}: id={}", id);
    }
}
```

**Key Rules**:
- ✅ Visibility inside `{module}.internal` is not the module boundary; public or
  package-private is acceptable (ADR-0002). Cross-module access is blocked by
  Spring Modulith.
- ✅ `@Transactional(readOnly = true)` by default
- ✅ `@Transactional` on write methods
- ✅ Always check `organizationId` for security
- ✅ Throw `{Entity}NotFoundException` (404) for unauthorized, not `ForbiddenException` (403)
- ✅ Use typed exception classes in the owning capability's `.errors`
  subpackage for all domain errors; do not throw base exceptions with inline
  strings (ADRs 0021-0022)
- ✅ Service-level validation uses ordered pure `ValidationRule<WriteDto>`
  components injected as `List<ValidationRule<WriteDto>>` and evaluated with
  `ValidationRuleResolver.validateAggregated(dto, rules)` before
  side effects/lookups; use `validateFailFast(dto, rules)` when only the first
  failure should be returned. Aggregated mode collects field-level
  `ValidationException` failures and throws fieldless validation exceptions
  immediately (ADR-0023)
- ✅ Check uniqueness constraints before saving (hostname, name, etc.)
- ✅ Save with `ConflictSafeSave.saveAndFlush(...)` and typed
  `ConstraintViolationResolver<WriteDto>` components in `.resolvers` for
  flush-time constraint conflicts; use a typed fallback exception and never
  parse SQL messages in services (ADRs 0020, 0022)
- ✅ Log important operations
- ✅ Package: `{module}.internal`

---

### Template 6: Creating a Controller

```java
package org.churchcrm.churchcrmapi.{module}.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.churchcrm.churchcrmapi.crosscutting.web.OrganizationId;
import org.churchcrm.churchcrmapi.{module}.{Entity}Dto;
import org.churchcrm.churchcrmapi.{module}.Post{Entity}Dto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST controller for {Entity} operations.
 */
@RestController
@RequestMapping("/{endpoint-path}")
@RequiredArgsConstructor
@Tag(name = "{Entities}", description = "{Entity} management endpoints")
public class {Entity}Controller {

    private final {Entity}Service service;

    /**
     * Get {entity} by ID.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @GetMapping("/{id}")
    @Operation(
        summary = "Get {entity} by ID",
        description = "Retrieves {entity} details. Users can only access their own organization.",
        security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "{Entity} found",
            content = @Content(schema = @Schema(implementation = {Entity}Dto.class))
        ),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized - Invalid or missing JWT",
            content = @Content
        ),
        @ApiResponse(
            responseCode = "404",
            description = "{Entity} not found or access denied",
            content = @Content
        )
    })
    public ResponseEntity<{Entity}Dto> get(
            @PathVariable UUID id,
            @OrganizationId UUID organizationId) {  // ← Rule #7: Must be UUID
        
        {Entity}Dto dto = service.getById(id, organizationId);
        return ResponseEntity.ok(dto);  // ← Rule #8: Return ResponseEntity
    }

    /**
     * Create new {entity}.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @PostMapping
    @PreAuthorize("hasRole('USER')")  // or 'ADMIN' as needed
    @Operation(
        summary = "Create {entity}",
        description = "Creates a new {entity}.",
        security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "201",
            description = "{Entity} created successfully"
        ),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid input",
            content = @Content
        ),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content
        ),
        @ApiResponse(
            responseCode = "409",
            description = "Conflict - {entity} already exists",
            content = @Content
        )
    })
    public ResponseEntity<{Entity}Dto> create(
            @RequestBody @Valid Post{Entity}Dto dto,
            @OrganizationId UUID organizationId) {
        
        {Entity}Dto created = service.create(dto, organizationId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);  // ← Rule #8
    }

    /**
     * Delete {entity}.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Delete {entity}",
        description = "Deletes {entity}. Requires ADMIN role.",
        security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "204",
            description = "{Entity} deleted successfully"
        ),
        @ApiResponse(
            responseCode = "401",
            description = "Unauthorized",
            content = @Content
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Forbidden - requires ADMIN role",
            content = @Content
        ),
        @ApiResponse(
            responseCode = "404",
            description = "{Entity} not found",
            content = @Content
        )
    })
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @OrganizationId UUID organizationId) {
        
        service.delete(id, organizationId);
        return ResponseEntity.noContent().build();  // ← Rule #8
    }
}
```

**Key Rules**:
- ✅ All methods return `ResponseEntity<T>` (Rule #8)
- ✅ `@OrganizationId UUID organizationId` parameters (Rule #7)
- ✅ `@Valid` annotation on request bodies for validation
- ✅ OpenAPI annotations for documentation
- ✅ `@PreAuthorize` for role-based access
- ✅ Package: `{module}.internal`

---

### Template 6b: Paged search endpoint (ADR-0019)

Reference implementations: `FamilyService.search`, `PersonService.search`,
`FamilySortResolver`, `PersonSortResolver`, and the membership search
integration tests. See also
`.agents/skills/church-crm-backend/SKILL.md`.

```java
// 1. Public filter record in {module}/
public record {Entity}SearchFilter(
    @Schema(description = "Optional case-insensitive name fragment")
    String name
) {}

// 2. Internal sort whitelist in {module}.internal[.{capability}].resolvers
@Component
public class {Entity}SortResolver implements SortResolver {
    private static final Map<String, Function<Sort.Direction, Sort>> SORT_FIELDS = Map.of(
        "name", direction -> Sort.by(new Sort.Order(direction, "name")),
        "updatedAt", direction -> Sort.by(new Sort.Order(direction, "audit.updatedAt"))
    );

    @Override
    public Map<String, Function<Sort.Direction, Sort>> sortFields() {
        return SORT_FIELDS;
    }
}

// 3. Service method
public PageResponse<{Entity}SummaryDto> search(
        {Entity}SearchFilter filter,
        Pageable pageable,
        UUID organizationId) {
    pageable = PageableSortResolver.resolve(pageable, sortResolver);

    Page<{Entity}> page = repository.findAll(
            mapper.toSpecification(filter, organizationId),
            pageable);

    return PageResponse.from(page.map(mapper::toSummary));
}

// 4. Controller endpoint
@GetMapping
@PaginationQueryParams
public ResponseEntity<PageResponse<{Entity}SummaryDto>> search(
        @ParameterObject @ModelAttribute {Entity}SearchFilter filter,
        @Parameter(hidden = true) Pageable pageable,
        @OrganizationId UUID organizationId) {
    return ResponseEntity.ok(service.search(filter, pageable, organizationId));
}
```

**Key Rules**:
- ✅ Request `page`/`pageSize` are one-based (normalized by
  `application.yml`, default 20, max 100); `PageResponse.page` is zero-based.
- ✅ Sort is whitelisted through a `SortResolver` in the capability's
  `.resolvers` subpackage (ADR-0022) and resolved with
  `PageableSortResolver.resolve`; defaults and ties use
  `audit.updatedAt,asc` (no UUID tie-breaker).
- ✅ Unsupported `sort` throws `InvalidSortException` → 400 with
  `allowedFields`.
- ✅ Cross-church or unknown filters return an empty page with zero totals,
  never 404/400.
- ✅ List read models are query-shaped; omit audit fields and heavy
  collections. Add `@EntityGraph` for to-one associations and assert constant
  statement counts with Hibernate statistics.
- ✅ Document `@PaginationQueryParams`, `sort` allowed values, and 400
  responses in OpenAPI.

---

### Template 6c: Creating a Validation Rule (ADR-0023)

```java
package org.churchcrm.churchcrmapi.{module}.internal[.{capability}].validators;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRule;
import org.churchcrm.churchcrmapi.{module}.Post{Entity}Dto;
import org.churchcrm.churchcrmapi.{module}.internal[.{capability}].errors.Invalid{Field}Exception;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Service-level validation for {field}. Pure: reads DTO fields only.
 */
@Component
@Order(100)
public class {Field}Rule implements ValidationRule<Post{Entity}Dto> {

    @Override
    public Optional<? extends ValidationException> validate(Post{Entity}Dto target) {
        if (/* invalid input */) {
            return Optional.of(new Invalid{Field}Exception());
        }
        return Optional.empty();
    }
}
```

```java
// In the owning service
private final List<ValidationRule<Post{Entity}Dto>> validationRules;

@Transactional
public {Entity}Dto create(Post{Entity}Dto dto, UUID organizationId) {
    ValidationRuleResolver.validateAggregated(dto, validationRules);
    // side effects, lookups, and persistence follow only for valid input
    return /* created DTO */;
}
```

**Key Rules**:
- ✅ Rule contract returns `Optional<? extends ValidationException>`; return
  one typed exception from the capability's `.errors` subpackage or
  `Optional.empty()` (ADR-0021, ADR-0023)
- ✅ Package: `{module}.internal[.{capability}].validators` (ADR-0022)
- ✅ Keep rules pure: read DTO fields only; no repositories, services,
  transactions, mutations, or payload logging
- ✅ Order explicitly with class-level `@Order` (for example 0, 100, 200);
  rule order determines aggregate error order and preserves API precedence
- ✅ Services inject `List<ValidationRule<WriteDto>>` and call
  `ValidationRuleResolver.validateAggregated(dto, rules)` before seeding,
  lookups, side effects, or persistence when all independent field errors
  should be returned; use `validateFailFast(dto, rules)` when only the first
  failure should be returned. Aggregated mode collects field-level
  `ValidationException` failures and rethrows a single failure unchanged
- ✅ Multi-error 400 responses retain `fieldErrors` and add an ordered
  `errors` array of `{field, message}` entries (ADR-0013, ADR-0023)
- ✅ Fieldless validation exceptions fail fast in aggregated mode; unexpected
  runtime exceptions thrown by a rule propagate immediately
- ✅ Keep Bean Validation annotations on write DTOs for request-shape checks
- ✅ Reference implementation: `PersonService` and
  `membership.internal.people.validators.*Rule`

---

### Template 7: Creating an Exception

```java
package org.churchcrm.churchcrmapi.{module}.internal[.{capability}].errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

/**
 * Exception for {Entity} not found.
 * Extends NotFoundException for automatic 404 handling.
 */
public class {Entity}NotFoundException extends NotFoundException {
    
    public {Entity}NotFoundException(UUID id) {
        super("{Entity}", id);
    }
}
```

**Available Base Exceptions**:
- `ValidationException` → 400 Bad Request
- `NotFoundException` → 404 Not Found
- `ConflictException` → 409 Conflict
- `ForbiddenException` → 403 Forbidden
- `UnauthorizedException` → 401 Unauthorized

**Key Rules**:
- ✅ Extend appropriate base exception directly
- ✅ Encapsulate fixed message/field/conflict metadata in constructors; pass
  dynamic values as constructor arguments (ADR-0021)
- ✅ Throw typed exception classes from services/resolvers/fallbacks, not raw
  base exceptions with inline strings (ADR-0021)
- ✅ Package: owner's `{module}.internal[.{capability}].errors` subpackage
  (ADR-0022; implementation type, not module public API unless cross-module use
  requires promotion)
- ✅ Omit `{capability}` when the module has no capability split (for example
  `organization.internal.errors`, `identity.internal.errors`)
- ✅ GlobalExceptionHandler automatically handles all base types

---

### Template 8: Creating a Domain Event

```java
package org.churchcrm.churchcrmapi.{module};

import java.time.Instant;
import java.util.UUID;

/**
 * Event published when {entity} is {action}.
 * Public API - can be consumed by other modules.
 */
public record {Entity}{Action}(
    UUID entityId,
    String entityName,
    Instant occurredAt
) {
    public {Entity}{Action}(UUID entityId, String entityName) {
        this(entityId, entityName, Instant.now());
    }
}
```

**Publishing Events**:
```java
@Service
public class {Entity}Service {
    private final ApplicationEventPublisher events;
    private final {Entity}Mapper mapper;

    @Transactional
    public void create(Post{Entity}Dto dto) {
        {Entity} entity = repository.save(entity);

        // Publish event using MapStruct mapper
        var event = mapper.to{Entity}Created(entity, dto);
        events.publishEvent(event);
    }
}
```

**Listening to Events**:
```java
@Service
class SomeOtherService {
    
    @ApplicationModuleListener  // Spring Modulith listener
    public void on({Entity}Created event) {
        // React to event
        log.info("Handling {Entity}Created: {}", event.entityId());
    }
}
```

**Key Rules**:
- ✅ Immutable `record` types
- ✅ Package: root module package (public API)
- ✅ Include timestamp
- ✅ Use `@ApplicationModuleListener` for cross-module events

---

## 🔒 Security Patterns

### Pattern 1: Organization-Scoped Access

**Always** validate organization ownership:

```java
public {Entity}Dto getById(UUID id, UUID organizationId) {
    {Entity} entity = repository.findById(id)
        .orElseThrow(() -> new {Entity}NotFoundException(id));
    
    // ⚠️ SECURITY CHECK - REQUIRED
    if (!entity.getOrganizationId().equals(organizationId)) {
        throw new {Entity}NotFoundException(id);  // 404, not 403!
    }
    
    return mapper.toDto(entity);
}
```

### Pattern 2: Security Through Obscurity

**Return 404 (not 403) for unauthorized access**:

```java
// ✅ CORRECT - Hides existence
throw new {Entity}NotFoundException(id);  // 404

// ❌ WRONG - Reveals existence
throw new ForbiddenException("Access denied");  // 403
```

### Pattern 3: Role-Based Access Control

```java
@PreAuthorize("hasRole('ADMIN')")  // Only admins
public ResponseEntity<Void> delete(...) { }

@PreAuthorize("hasRole('USER')")  // All authenticated users
public ResponseEntity<Dto> create(...) { }

// No annotation = requires authentication, no specific role
public ResponseEntity<Dto> get(...) { }
```

---

## 📦 Package Structure Rules

### Module Package Layout

```
{module}/
├── {Entity}Dto.java                 # Detail read DTO (public API)
├── {Entity}SummaryDto.java          # List read model (public API, query-shaped)
├── {Entity}SearchFilter.java        # Search filter record (public API)
├── Post{Entity}Dto.java             # Create DTO (public API)
├── Patch{Entity}Dto.java            # Update DTO (public API, when needed)
├── {Entity}Created.java             # Event (public API)
└── internal/
    └── {capability}/                # Omit when module has no capability split
        ├── {Entity}.java            # Entity (capability root)
        ├── {Entity}Repository.java  # Repository
        ├── {Entity}Mapper.java      # Mapper
        ├── {Entity}Service.java     # Service
        ├── {Entity}Controller.java  # Controller
        ├── {Entity}Specification.java # Specification
        ├── errors/
        │   ├── {Entity}NotFoundException.java
        │   ├── {Entity}NameAlreadyExistsException.java
        │   └── {Entity}ConflictException.java
        ├── resolvers/
        │   ├── {Entity}SortResolver.java
        │   └── {Entity}NameConflictResolver.java
        ├── validators/              # When Bean Validation or service rules exist
        │   ├── Valid{Field}.java
        │   ├── {Field}Validator.java
        │   └── {Entity}Rule.java    # Service-level ValidationRule (ADR-0023)
        └── config/                  # Optional configuration/properties
```

Implementation packages may group capabilities into subpackages (for example
`{module}.internal.families`); the `.internal` boundary applies to the whole
subtree. Organize each capability by responsibility (ADR-0022): keep core
lifecycle types at the capability root and put exceptions, resolvers,
validators, and optional config in canonical subpackages. When a module has no
capability split, use the subpackages directly under `.internal` (for example
`organization.internal.errors`). Nested subpackages remain implementation
types, never public module API. Java visibility inside `.internal` is not the
module boundary (ADR-0002); cross-module access is rejected by
`ApplicationModules.verify()`.

**Public API** (root package):
- Read/write DTOs and query-shaped list read models (`Post*`/`Patch*`,
  `*Dto`, `*SummaryDto`/`*ListItemDto`)
- Search filters
- Events
- Named interfaces for shared contracts (if needed)

**Internal** (`.internal` subtree):
- Capability root: entities/aggregates, repositories, mappers, service
  implementations, controllers, specifications, and small one-off converters
- `.errors`: typed domain exceptions and internal runtime wrappers (unless
  promoted to public API for cross-module use; ADR-0021)
- `.resolvers`: `SortResolver`/sort-field and `ConstraintViolationResolver`
  implementations (ADRs 0019-0020)
- `.validators`: custom Bean Validation annotations and
  `ConstraintValidator` implementations, plus pure service-level
  `ValidationRule<WriteDto>` components evaluated by `ValidationRuleResolver`
  (ADR-0023)
- `.config`: optional configuration and properties classes (existing
  `identity.internal.config` precedent)
- Tests stay in the nearest existing test package rather than mirroring every
  implementation subpackage

---

## ✅ ArchUnit Rules Reference

### Rule #1: Embedded Audit Field
```java
@Embedded
private Audit audit;  // Must be named "audit"
```

### Rule #2: UUID Primary Keys
```java
@Id
@GeneratedValue(strategy = GenerationType.UUID)
private UUID id;  // Must be UUID type
```

### Rule #3: Audit Class @Embeddable
```java
@Embeddable
public record Audit(...) {}
```

### Rule #4: No Entity Inheritance
```java
// ❌ NOT ALLOWED
@Entity
class Child extends Parent { }

// ✅ CORRECT
@Entity
class Child {
    @Embedded private Audit audit;
}
```

### Rule #5: Audit Field Naming
```java
@Embedded
private Audit audit;  // Must be named exactly "audit"
```

### Rule #6: EntityListeners Annotation
```java
@Entity
@EntityListeners(AuditingEntityListener.class)  // REQUIRED
public class {Entity} { }
```

### Rule #7: @OrganizationId Must Use UUID
```java
// ✅ CORRECT
public ResponseEntity<Dto> get(@OrganizationId UUID organizationId) { }

// ❌ WRONG - Fails ArchUnit test
public ResponseEntity<Dto> get(@OrganizationId String organizationId) { }
```

### Rule #8: Controllers Return ResponseEntity
```java
// ✅ CORRECT
@GetMapping("/{id}")
public ResponseEntity<Dto> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
}

// ❌ WRONG - Fails ArchUnit test
@GetMapping("/{id}")
public Dto get(@PathVariable UUID id) {
    return service.get(id);
}
```

---

## 🧪 Testing Generated Code

After generating code, **always run**:

```bash
# Compile
./mvnw clean compile

# Run ArchUnit and Modulith boundary tests
./mvnw test -Dtest=ArchitectureTest,ChurchCrmApiApplicationTests

# Check specific rule
./mvnw test -Dtest=ArchitectureTest#organizationIdParametersShouldBeUuid
```

**All 8 ArchUnit tests and `ApplicationModules.verify()` must pass** before
considering code complete. Integration tests use real PostgreSQL/Keycloak
(ADR-0016); add query-count tests (Hibernate statistics) for paged reads that
load to-one associations (ADR-0019).

---

## 🚨 Common Mistakes to Avoid

### ❌ Mistake 1: Returning DTO directly from controller
```java
// WRONG
@GetMapping("/{id}")
public ChurchDto get(@PathVariable UUID id) {
    return service.get(id);  // Fails Rule #8
}

// CORRECT
@GetMapping("/{id}")
public ResponseEntity<ChurchDto> get(@PathVariable UUID id) {
    return ResponseEntity.ok(service.get(id));
}
```

### ❌ Mistake 2: Using String for @OrganizationId
```java
// WRONG
public void method(@OrganizationId String org) { }  // Fails Rule #7

// CORRECT
public void method(@OrganizationId UUID org) { }
```

### ❌ Mistake 3: Missing Audit field
```java
// WRONG
@Entity
public class Product {
    @Id private UUID id;
    // Missing @Embedded Audit audit;  // Fails Rule #1
}

// CORRECT
@Entity
@EntityListeners(AuditingEntityListener.class)
public class Product {
    @Id private UUID id;
    @Embedded private Audit audit;
}
```

### ❌ Mistake 4: Using entity inheritance
```java
// WRONG - Fails Rule #4
@Entity
abstract class BaseEntity { }

@Entity
class Product extends BaseEntity { }

// CORRECT - Use composition
@Entity
class Product {
    @Embedded private Audit audit;
}
```

### ❌ Mistake 5: Not checking organization ownership
```java
// WRONG - Security vulnerability!
public Dto get(UUID id, UUID organizationId) {
    return repository.findById(id)
        .map(mapper::toDto)
        .orElseThrow(() -> new EntityNotFoundException(id));
}

// CORRECT - Check ownership
public Dto get(UUID id, UUID organizationId) {
    Entity entity = repository.findById(id)
        .orElseThrow(() -> new EntityNotFoundException(id));
    
    if (!entity.getOrganizationId().equals(organizationId)) {
        throw new EntityNotFoundException(id);  // 404!
    }
    
    return mapper.toDto(entity);
}
```

### ❌ Mistake 6: Returning 403 for unauthorized access
```java
// WRONG - Leaks information
if (!entity.getOrganizationId().equals(organizationId)) {
    throw new ForbiddenException("Access denied");  // 403 reveals it exists
}

// CORRECT - Security through obscurity
if (!entity.getOrganizationId().equals(organizationId)) {
    throw new EntityNotFoundException(id);  // 404 hides existence
}
```

### ❌ Mistake 7: Passing free-form `Sort` or returning `Page<T>`
```java
// WRONG - no whitelist, leaks Spring Data envelope
@GetMapping
public Page<EntityDto> search(Pageable pageable) {
    return repository.findAll(pageable).map(mapper::toDto);
}

// CORRECT - whitelisted sort and project envelope (ADR-0019)
pageable = PageableSortResolver.resolve(pageable, sortResolver);
Page<Entity> page = repository.findAll(spec, pageable);
return PageResponse.from(page.map(mapper::toSummary));
```

---

## 📚 Additional Resources

- **[docs/adr/README.md](docs/adr/README.md)** — Architecture Decision Record index (ADRs 0001-0023)
- **[.agents/skills/church-crm-backend/SKILL.md](.agents/skills/church-crm-backend/SKILL.md)** — Project-specific backend conventions and overrides for pinned upstream skills
- **[docs/adr/0019-paged-search-filtering-and-sorting.md](docs/adr/0019-paged-search-filtering-and-sorting.md)** — Paged search, filtering, and sorting contract
- **[docs/adr/0020-composable-constraint-violation-resolution.md](docs/adr/0020-composable-constraint-violation-resolution.md)** — Database constraint conflict resolution through typed resolvers
- **[docs/adr/0021-typed-domain-exceptions.md](docs/adr/0021-typed-domain-exceptions.md)** — Typed domain exceptions for service-layer errors
- **[docs/adr/0022-organize-capability-internals-by-responsibility.md](docs/adr/0022-organize-capability-internals-by-responsibility.md)** — Responsibility subpackages inside capability internals
- **[docs/adr/0023-aggregate-service-validation-errors.md](docs/adr/0023-aggregate-service-validation-errors.md)** — Ordered pure service validation rules with aggregated field errors
- **[openspec/config.yaml](openspec/config.yaml)** — OpenSpec project context and artifact rules

---

## 🗄️ Database Constraints for Business Rules

When implementing business rules that must be enforced at the database level:

- **Uniqueness constraints**: Add UNIQUE indexes for fields like hostname
- **Partial indexes**: Use WHERE clauses for conditional uniqueness (e.g., one main congregation per church)
- **Foreign keys**: Always include CASCADE DELETE for proper relationship management
- **Check constraints**: For complex business rules that can be expressed in SQL
- **Conflict mapping**: Map flush-time `DataIntegrityViolationException` through
  typed `ConstraintViolationResolver<WriteDto>` components in `.resolvers` and
  `ConflictSafeSave.saveAndFlush(...)` with a service-specific typed
  `RuntimeException` fallback; keep friendly pre-checks before saving (ADRs
  0020-0022)

Example partial unique index for one main congregation per church:
```sql
CREATE UNIQUE INDEX idx_congregations_main_per_church
ON organization.congregations(church_id)
WHERE is_main = true;
```

---

## 🔄 Code Generation Workflow

1. **Read AGENTS.md** (this file)
2. **Read `docs/adr/README.md`** and the relevant ADR(s)
3. **Load `.agents/skills/church-crm-backend/SKILL.md`**
4. **Choose appropriate template** from above
5. **Replace placeholders** with actual names
6. **Generate code** using Serena MCP tools only:
   - `serena_create_text_file` for new files
   - `serena_replace_content` for existing file edits
   - `serena_read_file` to read files
   - `serena_find_file` to find files
   - `serena_search_for_pattern` to search code
   - `serena_execute_shell_command` for compilation/testing
7. **Run compilation**: `serena_execute_shell_command "./mvnw clean compile"`
8. **Run ArchUnit and Modulith tests**: `serena_execute_shell_command "./mvnw test -Dtest=ArchitectureTest,ChurchCrmApiApplicationTests"`
9. **Fix violations** if any using Serena tools
10. **Verify all 8 rules and `ApplicationModules.verify()` pass**
11. **Run full test suite**: `serena_execute_shell_command "./mvnw test"`
12. **Code review** and merge

---

## 🎯 Success Criteria

Generated code is complete when:

✅ Compiles without errors  
✅ All 8 ArchUnit rules and `ApplicationModules.verify()` pass  
✅ Follows templates and the project-owned backend skill  

✅ Places internal types by responsibility (`errors`, `resolvers`, `validators`, capability root) per ADR-0022

✅ Service-level validation uses ordered pure `ValidationRule<WriteDto>` components and `ValidationRuleResolver` aggregates field-level 400 errors (ADR-0023)

✅ Has OpenAPI documentation  
✅ Includes organization-scoped security  
✅ Returns ResponseEntity from controllers  
✅ Separates write and read DTOs; list read models are query-shaped  
✅ Paged search endpoints follow ADR-0019  
✅ Uses base exception types  
✅ Has proper logging  

---

## 📝 Template Variables Reference

Common placeholders used in templates:

| Placeholder | Example | Description |
|-------------|---------|-------------|
| `{module}` | `organization` | Module name |
| `{Entity}` | `Church` | Entity class name (PascalCase) |
| `{entity}` | `church` | Entity name (lowercase) |
| `{Entities}` | `Churches` | Plural entity name |
| `{endpoint-path}` | `churches` | URL path (plural, kebab-case) |
| `{schema}` | `organization` | Database schema name |
| `{table_name}` | `churches` | Database table name (snake_case) |
| `{Action}` | `Created` | Event action (PascalCase) |
| `{action}` | `created` | Event action (lowercase) |

---

## 🆘 Troubleshooting

### Problem: ArchUnit test fails

**Solution**: Check which rule failed and consult the corresponding template above.

### Problem: Compilation error on @OrganizationId

**Solution**: Ensure parameter type is `UUID`, not `String` or any other type (Rule #7).

### Problem: MapStruct not generating implementation

**Solution**: Run `serena_execute_shell_command "./mvnw clean compile"` to trigger annotation processing.

### Problem: Audit fields not populated

**Solution**: Ensure entity has `@EntityListeners(AuditingEntityListener.class)` (Rule #6).

### Problem: Controller method returns wrong status

**Solution**: Use explicit `ResponseEntity.status()` or helper methods like `ResponseEntity.ok()`.

### Problem: Using legacy file tools

**Solution**: Always use Serena MCP tools instead of legacy tools:
- Use `serena_read_file` instead of `read`
- Use `serena_create_text_file` instead of `write`
- Use `serena_replace_content` instead of `edit`
- Use `serena_search_for_pattern` instead of `grep` or `rg`
- Use `serena_find_file` instead of `glob`
- Use `serena_execute_shell_command` instead of `bash`

---

**Remember**: When in doubt, check existing code in the `organization` and `membership` modules for reference implementations! For paged search, read `FamilyService`/`PersonService` and ADR-0019.
