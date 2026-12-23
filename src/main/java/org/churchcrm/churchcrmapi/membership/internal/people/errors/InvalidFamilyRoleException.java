package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class InvalidFamilyRoleException extends ValidationException {

    public InvalidFamilyRoleException() {
        super(
                "Invalid family role",
                "familyRole",
                "Family role is not configured or is inactive for this church");
    }
}
