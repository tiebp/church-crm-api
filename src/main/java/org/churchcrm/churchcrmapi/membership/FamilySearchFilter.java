package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Query parameters for family search.
 */
@Schema(description = "Family search query parameters")
public record FamilySearchFilter(

        @Schema(description = "Case-insensitive family name fragment")
        String name
) {}
