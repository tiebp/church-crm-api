package org.churchcrm.churchcrmapi.membership.internal.roles.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class FamilyRoleConflictException extends ConflictException {

    public FamilyRoleConflictException() {
        super("Family role conflicts with an existing record");
    }
}
