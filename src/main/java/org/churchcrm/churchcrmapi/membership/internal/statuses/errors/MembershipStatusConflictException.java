package org.churchcrm.churchcrmapi.membership.internal.statuses.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class MembershipStatusConflictException extends ConflictException {

    public MembershipStatusConflictException() {
        super("Membership status conflicts with an existing record");
    }
}
