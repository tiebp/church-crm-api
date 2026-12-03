package org.churchcrm.churchcrmapi.membership;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Membership information for a person.
 * The status label is server-resolved and ignored on creation requests.
 */
@Schema(description = "Person membership information")
public record PersonMembershipInfoDto(
        @Schema(description = "Active membership status code", example = "member", required = true)
        @NotBlank(message = "Status code cannot be blank")
        @Size(max = 50, message = "Status code must be at most 50 characters")
        String statusCode,

        @Schema(description = "Baptism date in ISO-8601 format", example = "2000-01-01")
        @JsonFormat(pattern = "yyyy-MM-dd")
        @PastOrPresent(message = "Baptism date cannot be in the future")
        LocalDate baptismDate,

        @Schema(description = "Membership date in ISO-8601 format", example = "2010-06-20")
        @JsonFormat(pattern = "yyyy-MM-dd")
        @PastOrPresent(message = "Membership date cannot be in the future")
        LocalDate membershipDate,

        @Schema(description = "Friend date in ISO-8601 format", example = "2019-01-01")
        @JsonFormat(pattern = "yyyy-MM-dd")
        @PastOrPresent(message = "Friend date cannot be in the future")
        LocalDate friendDate,

        @Schema(description = "Human-readable status label, resolved by the server", example = "Member",
                accessMode = Schema.AccessMode.READ_ONLY)
        String statusLabel
) {
    public PersonMembershipInfoDto {
        statusCode = normalize(statusCode);
        statusLabel = normalize(statusLabel);
    }

    public PersonMembershipInfoDto(
            String statusCode,
            LocalDate baptismDate,
            LocalDate membershipDate,
            LocalDate friendDate) {
        this(statusCode, baptismDate, membershipDate, friendDate, null);
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
