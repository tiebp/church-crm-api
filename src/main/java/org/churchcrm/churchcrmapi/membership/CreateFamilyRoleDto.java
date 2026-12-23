package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating a FamilyRole.
 * No id, church, active, or audit fields (server-generated).
 */
@Schema(description = "Request to create a family role")
public record CreateFamilyRoleDto(
        @Schema(description = "Machine-readable role code", example = "guardian",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Code cannot be blank")
        @Size(min = 1, max = 50, message = "Code must be between 1 and 50 characters")
        @Pattern(regexp = "^[a-z][a-z0-9_]*$",
                message = "Code must start with a lowercase letter and contain only lowercase letters, digits, and underscores")
        String code,

        @Schema(description = "Human-readable role label", example = "Guardian",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Label cannot be blank")
        @Size(min = 1, max = 100, message = "Label must be between 1 and 100 characters")
        String label,

        @Schema(description = "Ordering position within the church; defaults to 0", example = "40")
        @PositiveOrZero(message = "Sort order must be zero or greater")
        Integer sortOrder
) {
}
