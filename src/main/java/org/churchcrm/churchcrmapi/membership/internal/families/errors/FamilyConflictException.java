package org.churchcrm.churchcrmapi.membership.internal.families.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class FamilyConflictException extends ConflictException {

    public FamilyConflictException() {
        super("Family conflicts with an existing record");
    }
}
