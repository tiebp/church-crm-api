package org.churchcrm.churchcrmapi.membership;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;

/**
 * DTO for creating a Person.
 * No id, churchId, familyId, or audit fields (server-generated or derived from the path/JWT).
 */
@Schema(description = "Request to create a person inside an existing family")
public record CreatePersonDto(
        @Schema(description = "Person name", required = true)
        @NotNull(message = "Name is required")
        @Valid
        PersonNameDto name,

        @Schema(description = "Family role code", example = "wife", required = true,
                allowableValues = {"husband", "wife", "child", "other"})
        @NotBlank(message = "Family role cannot be blank")
        @Pattern(regexp = "husband|wife|child|other",
                message = "Family role must be one of husband, wife, child, other")
        String familyRole,

        @Schema(description = "Birth date in ISO-8601 format", example = "1985-04-12")
        @JsonFormat(pattern = "yyyy-MM-dd")
        @PastOrPresent(message = "Date of birth cannot be in the future")
        LocalDate dateOfBirth,

        @Schema(description = "Optional contact information")
        @Valid
        PersonContactInfoDto contactInfo,

        @Schema(description = "Membership information", required = true)
        @NotNull(message = "Membership information is required")
        @Valid
        PersonMembershipInfoDto membershipInfo
) {
}
