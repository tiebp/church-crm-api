package org.churchcrm.churchcrmapi.organization;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Congregation detail read model.
 * Immutable record type for single-resource API responses.
 */
@Schema(description = "Congregation information")
public record CongregationDto(
        @Schema(description = "Congregation unique identifier", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID id,

        @Schema(description = "Church ID (organization)", example = "9987eb71-8050-4e44-8f4e-179564bfccca")
        UUID churchId,

        @Schema(description = "Congregation name", example = "North Campus")
        String name,

        @Schema(description = "Whether this is the church's main congregation")
        Boolean isMain,

        @Schema(description = "Congregation address")
        AddressDto address,

        @Schema(description = "User who created this congregation")
        String createdBy,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "User who last modified this congregation")
        String updatedBy,

        @Schema(description = "Last modification timestamp")
        Instant updatedAt
) {
}
