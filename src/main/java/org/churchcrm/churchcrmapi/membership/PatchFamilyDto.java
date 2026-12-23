package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Request DTO for updating family basic details.
 * Name is required; omitted congregationId means unchanged.
 */
@Schema(description = "Request to update a family's name and/or congregation")
public record PatchFamilyDto(
        @Schema(
                description = "Family name; required, 3-200 characters after trimming",
                example = "Doe",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Name cannot be blank")
        @Size(min = 3, max = 200, message = "Name must be between 3 and 200 characters")
        String name,

        @Schema(description = "Optional congregation ID within the caller's church; omitted means unchanged")
        UUID congregationId
) {
    public PatchFamilyDto {
        if (name != null) {
            name = name.trim();
        }
    }
}
