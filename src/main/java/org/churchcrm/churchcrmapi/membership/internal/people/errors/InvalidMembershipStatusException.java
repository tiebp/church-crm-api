package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class InvalidMembershipStatusException extends ValidationException {

    public InvalidMembershipStatusException() {
        super(
                "Invalid membership status",
                "membershipInfo.statusCode",
                "Membership status is not configured or is inactive for this church");
    }
}
