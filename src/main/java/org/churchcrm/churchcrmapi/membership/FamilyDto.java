package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Family read model.
 * Immutable record type for API responses.
 */
@Schema(description = "Family information")
public record FamilyDto(
        @Schema(description = "Family ID", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID id,

        @Schema(description = "Church ID (organization)", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID churchId,

        @Schema(description = "Congregation ID", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID congregationId,

        @Schema(description = "Family name", example = "Doe")
        String name,

        @Schema(description = "Family address")
        FamilyAddressDto address,

        @Schema(description = "Wedding date", example = "2005-06-18")
        LocalDate weddingDate,

        @Schema(description = "People in this family")
        List<PersonDto> people,

        @Schema(description = "User who created this family")
        String createdBy,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "User who last modified this family")
        String updatedBy,

        @Schema(description = "Last modification timestamp")
        Instant updatedAt
) {
}
