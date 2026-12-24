package org.churchcrm.churchcrmapi.organization;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.churchcrm.churchcrmapi.crosscutting.utils.StringUtils;

/**
 * Request DTO for creating a congregation.
 * No id, churchId, isMain, or audit fields (server-generated).
 */
@Schema(description = "Request to create a congregation")
public record PostCongregationDto(
        @Schema(description = "Congregation name", example = "North Campus", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Name cannot be blank")
        @Size(min = 3, max = 200, message = "Name must be between 3 and 200 characters")
        String name,

        @Schema(description = "Optional congregation address", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        @Valid
        AddressDto address
) {
    public PostCongregationDto {
        name = StringUtils.normalize(name);
        if (address != null) {
            address = new AddressDto(
                    StringUtils.normalize(address.line1()),
                    StringUtils.normalize(address.line2()),
                    StringUtils.normalize(address.city()),
                    StringUtils.normalize(address.postalCode()));
        }
    }
}
