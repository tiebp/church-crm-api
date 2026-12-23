package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * DTO for Person.
 * Immutable record type for API responses.
 */
@Schema(description = "Person information")
public record PersonDto(
        @Schema(description = "Person ID", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID id,

        @Schema(description = "Church ID (organization)", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID churchId,

        @Schema(description = "Family ID", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID familyId,

        @Schema(description = "Family name", example = "Doe")
        String familyName,

        @Schema(description = "Person name")
        PersonNameDto name,

        @Schema(description = "Stored family role code", example = "wife")
        String familyRole,

        @Schema(description = "Resolved family role label, including inactive roles", example = "Wife")
        String familyRoleLabel,

        @Schema(description = "Birth date", example = "1985-04-12")
        LocalDate dateOfBirth,

        @Schema(description = "Contact information")
        PersonContactInfoDto contactInfo,

        @Schema(description = "Membership information")
        PersonMembershipInfoDto membershipInfo,

        @Schema(description = "User who created this person")
        String createdBy,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "User who last modified this person")
        String updatedBy,

        @Schema(description = "Last modification timestamp")
        Instant updatedAt
) {
}
