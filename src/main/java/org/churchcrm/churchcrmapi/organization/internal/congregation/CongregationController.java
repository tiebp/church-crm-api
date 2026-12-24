package org.churchcrm.churchcrmapi.organization.internal.congregation;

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
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.CongregationSummaryDto;
import org.churchcrm.churchcrmapi.organization.PostCongregationDto;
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
 * REST controller for congregation operations.
 */
@RestController
@RequestMapping("/churches/congregation")
@RequiredArgsConstructor
@Tag(name = "Congregations", description = "Congregation management endpoints")
public class CongregationController {

    private final CongregationService service;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Create congregation",
            description = "Creates a non-main congregation for the church from the JWT organization_id claim. " +
                    "Requires the ADMIN role. Any church or main flag supplied by the client is ignored.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Congregation created successfully",
                    content = @Content(schema = @Schema(implementation = CongregationDto.class))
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
                    responseCode = "404",
                    description = "Church not found for the JWT organization",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflict - congregation could not be persisted",
                    content = @Content
            )
    })
    public ResponseEntity<CongregationDto> create(
            @RequestBody @Valid PostCongregationDto dto,
            @OrganizationId UUID organizationId) {

        CongregationDto created = service.create(dto, organizationId);
        return ResponseEntity
                .created(URI.create("/churches/congregation/" + created.id()))
                .body(created);
    }

    @GetMapping
    @Operation(
            summary = "List congregations",
            description = "Lists congregations for the church from the JWT organization_id claim, " +
                    "ordered main first, then by name ascending and id ascending.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Congregations returned successfully",
                    content = @Content(schema = @Schema(implementation = CongregationSummaryDto.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            )
    })
    public ResponseEntity<List<CongregationSummaryDto>> list(
            @OrganizationId UUID organizationId) {

        return ResponseEntity.ok(service.list(organizationId));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get congregation by ID",
            description = "Retrieves a congregation that belongs to the caller's church. " +
                    "Returns 404 when the congregation does not exist or belongs to another church.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Congregation found",
                    content = @Content(schema = @Schema(implementation = CongregationDto.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Congregation not found or access denied",
                    content = @Content
            )
    })
    public ResponseEntity<CongregationDto> get(
            @Parameter(description = "Congregation UUID", required = true,
                    example = "550e8400-e29b-41d4-a716-446655440000")
            @PathVariable UUID id,
            @OrganizationId UUID organizationId) {

        return ResponseEntity.ok(service.getById(id, organizationId));
    }
}
