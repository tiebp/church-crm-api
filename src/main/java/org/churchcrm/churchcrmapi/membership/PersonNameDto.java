package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Name value object in a person read model.
 */
@Schema(description = "Person name information")
public record PersonNameDto(
        @Schema(description = "First name", example = "Jane")
        String firstName,

        @Schema(description = "Middle name", example = "Ann")
        String middleName,

        @Schema(description = "Last name", example = "Doe")
        String lastName
) {
}
