package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Query-shaped family list read model.
 * Intentionally omits the roster and audit fields.
 */
@Schema(description = "Family summary for list results")
public record FamilySummaryDto(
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
        LocalDate weddingDate
) {
}
