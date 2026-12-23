package org.churchcrm.churchcrmapi.membership.internal.roles;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.churchcrm.churchcrmapi.crosscutting.web.OrganizationId;
import org.churchcrm.churchcrmapi.membership.CreateFamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * REST controller for FamilyRole operations.
 */
@RestController
@RequestMapping("/membership/family-roles")
@RequiredArgsConstructor
@Tag(name = "Family Roles", description = "Family role configuration endpoints")
public class FamilyRoleController {

    private final FamilyRoleService service;

    /**
     * Create a custom family role for the caller's church.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Create family role",
            description = """
                    Creates a custom family role for the church from the JWT organization_id claim.
                    Requires the ADMIN role. Any churchId in the request body is ignored.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Family role created successfully",
                    content = @Content(schema = @Schema(implementation = FamilyRoleDto.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid input",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Forbidden - requires ADMIN role",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflict - duplicate family role code in this church",
                    content = @Content
            )
    })
    public ResponseEntity<FamilyRoleDto> create(
            @RequestBody @Valid CreateFamilyRoleDto dto,
            @OrganizationId UUID organizationId) {

        FamilyRoleDto created = service.create(dto, organizationId);
        return ResponseEntity
                .created(URI.create("/membership/family-roles/" + created.id()))
                .body(created);
    }

    /**
     * List all family roles for the caller's church.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @GetMapping
    @Operation(
            summary = "List family roles",
            description = "Lists all family roles for the church from the JWT organization_id claim, " +
                    "including inactive roles, ordered by sortOrder ascending.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Family roles returned successfully",
                    content = @Content(schema = @Schema(implementation = FamilyRoleDto.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            )
    })
    public ResponseEntity<List<FamilyRoleDto>> list(
            @OrganizationId UUID organizationId) {

        return ResponseEntity.ok(service.list(organizationId));
    }

    /**
     * Get a family role by ID.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Get family role by ID",
            description = "Retrieves a family role that belongs to the caller's church. " +
                    "Returns 404 when the role does not exist or belongs to another church.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Family role found",
                    content = @Content(schema = @Schema(implementation = FamilyRoleDto.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Family role not found or access denied",
                    content = @Content
            )
    })
    public ResponseEntity<FamilyRoleDto> get(
            @Parameter(description = "Family role UUID", required = true,
                    example = "9987eb71-8050-4e44-8f4e-179564bfccca")
            @PathVariable UUID id,
            @OrganizationId UUID organizationId) {

        return ResponseEntity.ok(service.getById(id, organizationId));
    }
}
