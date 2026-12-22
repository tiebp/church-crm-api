package org.churchcrm.churchcrmapi.membership.internal.families.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class FamilyNameAlreadyExistsException extends ConflictException {

    public FamilyNameAlreadyExistsException(String name) {
        super(
                "Family with this name already exists in this church",
                "name",
                name);
    }
}
