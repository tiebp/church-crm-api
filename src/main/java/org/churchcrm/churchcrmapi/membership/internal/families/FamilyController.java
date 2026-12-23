package org.churchcrm.churchcrmapi.membership.internal.families;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.churchcrm.churchcrmapi.crosscutting.web.OrganizationId;
import org.churchcrm.churchcrmapi.crosscutting.web.PageResponse;
import org.churchcrm.churchcrmapi.crosscutting.web.PaginationQueryParams;
import org.churchcrm.churchcrmapi.membership.FamilyDto;
import org.churchcrm.churchcrmapi.membership.FamilySearchFilter;
import org.churchcrm.churchcrmapi.membership.FamilySummaryDto;
import org.churchcrm.churchcrmapi.membership.PatchFamilyDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * REST controller for Family operations.
 */
@RestController
@RequestMapping("/membership/families")
@RequiredArgsConstructor
@Tag(name = "Families", description = "Family management endpoints")
public class FamilyController {

    private final FamilyService service;

    /**
     * Create a family for the caller's church.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @PostMapping
    @Operation(
            summary = "Create family",
            description = """
                    Creates a family for the church from the JWT organization_id claim.
                    Any authenticated user may create a family. Any churchId in the request body is ignored.
                    When congregationId is omitted the family is assigned to the church's main congregation.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Family created successfully",
                    content = @Content(schema = @Schema(implementation = FamilyDto.class))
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
                    responseCode = "404",
                    description = "Referenced congregation not found or the church has no main congregation",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflict - a family with this name already exists in this church",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content
            )
    })
    public ResponseEntity<FamilyDto> create(
            @RequestBody @Valid PostFamilyDto dto,
            @OrganizationId UUID churchId) {

        FamilyDto created = service.create(dto, churchId);
        return ResponseEntity
                .created(URI.create("/membership/families/" + created.id()))
                .body(created);
    }

    /**
     * Search families in the caller's church.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @GetMapping
    @Operation(
            summary = "Search families",
            description = """
                    Searches families in the church from the JWT organization_id claim.
                    Matches the family name case-insensitively. Results are paged and
                    ordered by oldest update first by default.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Family page returned"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid sort parameters",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            )
    })
    @Parameter(
            name = "sort",
            in = ParameterIn.QUERY,
            description = "Sort by name,asc or name,desc; ties and the default order use oldest update first",
            example = "name,asc")
    @PaginationQueryParams
    public ResponseEntity<PageResponse<FamilySummaryDto>> search(
            @ParameterObject @ModelAttribute FamilySearchFilter filter,
            @Parameter(hidden = true) Pageable pageable,
            @OrganizationId UUID churchId) {

        return ResponseEntity.ok(service.search(filter, pageable, churchId));
    }

    /**
     * Get a family by id, including its roster.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Get family by ID",
            description = """
                    Retrieves a family and its roster from the church in the JWT organization_id claim.
                    Any authenticated user may read a family. Returns 404 when the family does not exist
                    or belongs to another church.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Family found",
                    content = @Content(schema = @Schema(implementation = FamilyDto.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Family not found or access denied",
                    content = @Content
            )
    })
    public ResponseEntity<FamilyDto> get(
            @Parameter(description = "Family UUID", required = true,
                    example = "9987eb71-8050-4e44-8f4e-179564bfccca")
            @PathVariable UUID id,
            @OrganizationId UUID churchId) {

        return ResponseEntity.ok(service.getById(id, churchId));
    }

    /**
     * Update a family's name and/or congregation.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @PatchMapping("/{id}")
    @Operation(
            summary = "Update family basic details",
            description = """
                    Updates a family's required name and optional congregation within the church from
                    the JWT organization_id claim. An omitted congregationId remains unchanged; an
                    empty or otherwise invalid patch returns 400. Any authenticated user may update a
                    family. The congregation cannot be cleared.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Family updated or unchanged",
                    content = @Content(schema = @Schema(implementation = FamilyDto.class))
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
                    responseCode = "404",
                    description = "Family or referenced congregation not found or access denied",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflict - a family with this name already exists in this church",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content
            )
    })
    public ResponseEntity<FamilyDto> update(
            @Parameter(description = "Family UUID", required = true,
                    example = "9987eb71-8050-4e44-8f4e-179564bfccca")
            @PathVariable UUID id,
            @RequestBody @Valid PatchFamilyDto dto,
            @OrganizationId UUID churchId) {

        return ResponseEntity.ok(service.update(id, dto, churchId));
    }
}
