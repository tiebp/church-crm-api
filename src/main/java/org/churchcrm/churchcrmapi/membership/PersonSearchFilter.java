package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;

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

        @Schema(description = "Family role filter: husband, wife, child, or other",
                allowableValues = {"husband", "wife", "child", "other"})
        FamilyRoleDto familyRole,

        @Schema(description = "Membership status code filter")
        String statusCode
) {}