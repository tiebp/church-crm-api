package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Query-shaped person list read model.
 * Intentionally omits contact information, social networks, and audit fields.
 */
@Schema(description = "Person summary for list results")
public record PersonListItemDto(
        @Schema(description = "Person ID", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID id,

        @Schema(description = "Person name")
        PersonNameDto name,

        @Schema(description = "Family ID", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID familyId,

        @Schema(description = "Resolved family name", example = "Doe")
        String familyName,

        @Schema(description = "Stored family role code", example = "wife")
        String familyRole,

        @Schema(description = "Resolved family role label, including inactive roles", example = "Wife")
        String familyRoleLabel,

        @Schema(description = "Birth date", example = "1985-04-12")
        LocalDate dateOfBirth,

        @Schema(description = "Membership status information")
        PersonListMembershipInfoDto membershipInfo
) {
}
