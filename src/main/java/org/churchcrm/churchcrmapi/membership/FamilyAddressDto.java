package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Address value object in a family read model.
 */
@Schema(description = "Family address information")
public record FamilyAddressDto(
        @Schema(description = "First line of the address (street address)", example = "123 Main Street")
        String line1,

        @Schema(description = "Second line of the address (suite, apartment, etc.)", example = "Suite 100")
        String line2,

        @Schema(description = "City name", example = "Springfield")
        String city,

        @Schema(description = "State or province", example = "Illinois")
        String state,

        @Schema(description = "Country", example = "United States")
        String country,

        @Schema(description = "Postal/ZIP code", example = "62701")
        String postalCode
) {
}
