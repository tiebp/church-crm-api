package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class MembershipDateInFutureException extends ValidationException {

    public MembershipDateInFutureException() {
        super(
                "Invalid date",
                "membershipInfo.membershipDate",
                "Membership date cannot be in the future");
    }
}
