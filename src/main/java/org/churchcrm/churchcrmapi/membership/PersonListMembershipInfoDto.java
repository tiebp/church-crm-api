package org.churchcrm.churchcrmapi.membership;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Lightweight membership information for person list rows.
 */
@Schema(description = "Person list membership information")
public record PersonListMembershipInfoDto(
        @Schema(description = "Membership status code", example = "member")
        String statusCode,

        @Schema(description = "Resolved membership status label", example = "Member")
        String statusLabel
) {
}
