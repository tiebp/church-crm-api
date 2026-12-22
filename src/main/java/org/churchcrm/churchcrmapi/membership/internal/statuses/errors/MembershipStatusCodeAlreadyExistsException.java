package org.churchcrm.churchcrmapi.membership.internal.statuses.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class MembershipStatusCodeAlreadyExistsException extends ConflictException {

    public MembershipStatusCodeAlreadyExistsException(String code) {
        super(
                "Membership status with this code already exists in this church",
                "code",
                code);
    }
}
