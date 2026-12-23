package org.churchcrm.churchcrmapi.membership.internal.roles.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class FamilyRoleCodeAlreadyExistsException extends ConflictException {

    public FamilyRoleCodeAlreadyExistsException(String code) {
        super(
                "Family role with this code already exists in this church",
                "code",
                code);
    }
}
