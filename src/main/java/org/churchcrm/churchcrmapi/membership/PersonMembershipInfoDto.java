package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/**
 * Membership information in a person read model.
 * The status label is resolved by the server.
 */
@Schema(description = "Person membership information")
public record PersonMembershipInfoDto(
        @Schema(description = "Membership status code", example = "member")
        String statusCode,

        @Schema(description = "Baptism date in ISO-8601 format", example = "2000-01-01")
        LocalDate baptismDate,

        @Schema(description = "Membership date in ISO-8601 format", example = "2010-06-20")
        LocalDate membershipDate,

        @Schema(description = "Friend date in ISO-8601 format", example = "2019-01-01")
        LocalDate friendDate,

        @Schema(description = "Human-readable status label, resolved by the server", example = "Member")
        String statusLabel
) {
}
