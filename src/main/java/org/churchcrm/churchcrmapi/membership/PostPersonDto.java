package org.churchcrm.churchcrmapi.membership;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Request DTO for creating a Person inside an existing family.
 * No id, churchId, or audit fields (server-generated).
 */
@Schema(description = "Request to create a person inside an existing family")
public record PostPersonDto(
        @Schema(description = "Family UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true)
        @NotNull(message = "Family id is required")
        UUID familyId,

        @Schema(description = "Person name", required = true)
        @NotNull(message = "Name is required")
        @Valid
        PostPersonNameDto name,

        @Schema(description = "Family role code configured and active for the caller's church",
                example = "wife", required = true)
        @NotBlank(message = "Family role is required")
        String familyRole,

        @Schema(description = "Birth date in ISO-8601 format", example = "1985-04-12")
        @JsonFormat(pattern = "yyyy-MM-dd")
        @PastOrPresent(message = "Date of birth cannot be in the future")
        LocalDate dateOfBirth,

        @Schema(description = "Optional contact information")
        @Valid
        PostPersonContactInfoDto contactInfo,

        @Schema(description = "Membership information", required = true)
        @NotNull(message = "Membership information is required")
        @Valid
        PostPersonMembershipInfoDto membershipInfo
) {
}
