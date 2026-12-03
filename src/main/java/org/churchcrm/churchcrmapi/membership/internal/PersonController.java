package org.churchcrm.churchcrmapi.membership.internal;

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
import org.churchcrm.churchcrmapi.membership.CreatePersonDto;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * REST controller for Person operations.
 */
@RestController
@RequestMapping("/membership/families/{familyId}/people")
@RequiredArgsConstructor
@Tag(name = "People", description = "Person management endpoints")
public class PersonController {

    private final PersonService service;

    /**
     * Create a person inside an existing family in the caller's church.
     * Any authenticated user may create a person; no church role is required.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @PostMapping
    @Operation(
            summary = "Create person",
            description = """
                    Creates a person inside an existing family in the church from the JWT organization_id claim.
                    Any authenticated user may create a person. Any churchId in the request body is ignored.
                    Returns 404 when the family does not exist or belongs to another church.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Person created successfully",
                    content = @Content(schema = @Schema(implementation = PersonDto.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid input or membership status",
                    content = @Content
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
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content
            )
    })
    public ResponseEntity<PersonDto> create(
            @Parameter(description = "Family UUID", required = true,
                    example = "9987eb71-8050-4e44-8f4e-179564bfccca")
            @PathVariable UUID familyId,
            @RequestBody @Valid CreatePersonDto dto,
            @OrganizationId UUID churchId) {

        PersonDto created = service.create(dto, familyId, churchId);
        return ResponseEntity
                .created(URI.create("/people/" + created.id()))
                .body(created);
    }
}
