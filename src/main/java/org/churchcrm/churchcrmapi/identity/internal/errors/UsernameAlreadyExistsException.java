package org.churchcrm.churchcrmapi.identity.internal.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class UsernameAlreadyExistsException extends ConflictException {

    public UsernameAlreadyExistsException(String username) {
        super(
                "User with this username already exists in this organization",
                "username",
                username);
    }
}
