package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * Contact information in a person read model.
 */
@Schema(description = "Person contact information")
public record PersonContactInfoDto(
        @Schema(description = "Cell phone number", example = "+1 555 0100")
        String cellPhone,

        @Schema(description = "Home phone number", example = "+1 555 0101")
        String homePhone,

        @Schema(description = "Work phone number", example = "+1 555 0102")
        String workPhone,

        @Schema(description = "Email address", example = "jane.doe@example.com")
        String email,

        @Schema(description = "Social network handles keyed by network code",
                example = "{\"facebook\":\"jane.doe\",\"instagram\":\"janedoe\"}")
        Map<String, String> socialNetwork
) {
}
