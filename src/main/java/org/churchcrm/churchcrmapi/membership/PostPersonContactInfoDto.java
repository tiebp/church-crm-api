package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import org.churchcrm.churchcrmapi.crosscutting.utils.StringUtils;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.ValidSocialNetwork;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Contact information for a person creation request.
 * All fields are trimmed; blank optional fields become null.
 */
@Schema(description = "Person contact information")
public record PostPersonContactInfoDto(
        @Schema(description = "Cell phone number", example = "+1 555 0100")
        @Size(min = 3, max = 20, message = "Cell phone must be between 3 and 20 characters if provided")
        String cellPhone,

        @Schema(description = "Home phone number", example = "+1 555 0101")
        @Size(min = 3, max = 20, message = "Home phone must be between 3 and 20 characters if provided")
        String homePhone,

        @Schema(description = "Work phone number", example = "+1 555 0102")
        @Size(min = 3, max = 20, message = "Work phone must be between 3 and 20 characters if provided")
        String workPhone,

        @Schema(description = "Email address", example = "jane.doe@example.com")
        @Email(message = "Email must be a valid email address")
        @Size(max = 254, message = "Email must be at most 254 characters")
        String email,

        @Schema(description = "Social network handles keyed by network code",
                example = "{\"facebook\":\"jane.doe\",\"instagram\":\"janedoe\"}")
        @ValidSocialNetwork
        Map<String, String> socialNetwork
) {
    public PostPersonContactInfoDto {
        cellPhone = StringUtils.normalize(cellPhone);
        homePhone = StringUtils.normalize(homePhone);
        workPhone = StringUtils.normalize(workPhone);
        email = StringUtils.normalize(email);
        socialNetwork = normalizeSocialNetwork(socialNetwork);
    }

    private static Map<String, String> normalizeSocialNetwork(Map<String, String> value) {
        if (value == null || value.isEmpty()) {
            return null;
        }

        Map<String, String> normalized = new LinkedHashMap<>();
        value.forEach((code, handle) -> normalized.put(
                code == null ? null : code.trim(),
                StringUtils.normalize(handle)));
        return normalized;
    }
}
