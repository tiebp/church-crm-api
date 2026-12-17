package org.churchcrm.churchcrmapi.membership.internal.statuses.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class MembershipStatusDefaultAlreadyExistsException extends ConflictException {

    public MembershipStatusDefaultAlreadyExistsException() {
        super(
                "A default membership status already exists in this church",
                "isDefault",
                true);
    }
}
