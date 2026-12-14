package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Name value object for a person creation request.
 * All fields are trimmed; blank optional fields become null.
 */
@Schema(description = "Person name information")
public record PostPersonNameDto(
        @Schema(description = "First name", example = "Jane")
        @Size(min = 1, max = 50, message = "First name must be between 1 and 50 characters if provided")
        String firstName,

        @Schema(description = "Middle name", example = "Ann")
        @Size(min = 1, max = 100, message = "Middle name must be between 1 and 100 characters if provided")
        String middleName,

        @Schema(description = "Last name", example = "Doe", required = true)
        @NotBlank(message = "Last name cannot be blank")
        @Size(min = 1, max = 100, message = "Last name must be between 1 and 100 characters")
        String lastName
) {
    public PostPersonNameDto {
        firstName = normalize(firstName);
        middleName = normalize(middleName);
        lastName = normalize(lastName);
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
