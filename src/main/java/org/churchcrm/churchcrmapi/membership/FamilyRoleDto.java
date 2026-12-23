package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO for FamilyRole.
 * Immutable record type for API responses.
 */
@Schema(description = "Family role configured for a church")
public record FamilyRoleDto(
        @Schema(description = "Family role ID", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID id,

        @Schema(description = "Church ID (organization)", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID churchId,

        @Schema(description = "Machine-readable role code", example = "husband")
        String code,

        @Schema(description = "Human-readable role label", example = "Husband")
        String label,

        @Schema(description = "Ordering position within the church", example = "0")
        Integer sortOrder,

        @Schema(description = "Whether the role is active", example = "true")
        Boolean active,

        @Schema(description = "User who created this role")
        String createdBy,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "User who last modified this role")
        String updatedBy,

        @Schema(description = "Last modification timestamp")
        Instant updatedAt
) {
}
