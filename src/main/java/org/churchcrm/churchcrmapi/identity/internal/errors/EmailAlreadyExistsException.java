package org.churchcrm.churchcrmapi.identity.internal.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class EmailAlreadyExistsException extends ConflictException {

    public EmailAlreadyExistsException(String email) {
        super(
                "User with this email already exists in this organization",
                "email",
                email);
    }
}
