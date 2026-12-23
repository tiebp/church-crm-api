package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Query parameters for person search.
 */
@Schema(description = "Person search query parameters")
public record PersonSearchFilter(

        @Schema(description = "Case-insensitive first, middle, or last name fragment")
        String name,

        @Schema(description = "Family UUID filter")
        UUID familyId,

        @Schema(description = "Family role code filter; unknown codes return an empty page",
                example = "wife")
        String familyRole,

        @Schema(description = "Membership status code filter")
        String statusCode
) {}