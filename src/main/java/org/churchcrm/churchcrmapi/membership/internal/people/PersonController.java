package org.churchcrm.churchcrmapi.membership.internal.people;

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
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.PersonListItemDto;
import org.churchcrm.churchcrmapi.membership.PersonSearchFilter;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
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
@RequestMapping("/membership/people")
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
                    Creates a person inside the family identified by familyId in the request body.
                    The church comes from the JWT organization_id claim; any churchId in the request
                    body is ignored. Any authenticated user may create a person. familyRole must match
                    an active family role code configured for the caller's church. Returns 404 when the
                    family does not exist or belongs to another church.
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
                    description = "Invalid input, family role, or membership status",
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
            @RequestBody @Valid PostPersonDto dto,
            @OrganizationId UUID churchId) {

        PersonDto created = service.create(dto, churchId);
        return ResponseEntity
                .created(URI.create("/membership/people/" + created.id()))
                .body(created);
    }

    /**
     * Search people in the caller's church.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @GetMapping
    @Operation(
            summary = "Search people",
            description = """
                    Searches people in the church from the JWT organization_id claim.
                    Optional filters narrow the result by name, family, family role code, and
                    membership status code. Unknown status codes, unknown family role codes, and
                    families outside the caller's church return an empty page. Results are paged
                    and ordered by oldest update first by default.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Person page returned"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid paging or sort parameters",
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
    public ResponseEntity<PageResponse<PersonListItemDto>> search(
            @ParameterObject @ModelAttribute PersonSearchFilter filter,
            @Parameter(hidden = true) Pageable pageable,
            @OrganizationId UUID churchId) {

        return ResponseEntity.ok(service.search(filter, pageable, churchId));
    }

    /**
     * Get a person by id.
     * ArchUnit Rule #8: MUST return ResponseEntity
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Get person by ID",
            description = """
                    Retrieves a person from the church in the JWT organization_id claim, resolving
                    the current family name, family role label, and membership status label. Any
                    authenticated user may read a person. Returns 404 when the person does not exist
                    or belongs to another church.
                    """,
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Person found",
                    content = @Content(schema = @Schema(implementation = PersonDto.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing JWT",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Person not found or access denied",
                    content = @Content
            )
    })
    public ResponseEntity<PersonDto> get(
            @Parameter(description = "Person UUID", required = true,
                    example = "9987eb71-8050-4e44-8f4e-179564bfccca")
            @PathVariable UUID id,
            @OrganizationId UUID churchId) {

        return ResponseEntity.ok(service.getById(id, churchId));
    }
}
