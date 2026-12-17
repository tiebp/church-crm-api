package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class MissingFamilyIdException extends ValidationException {

    public MissingFamilyIdException() {
        super("Invalid family", "familyId", "Family id is required");
    }
}
