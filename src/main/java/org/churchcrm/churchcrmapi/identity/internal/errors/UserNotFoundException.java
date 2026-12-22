package org.churchcrm.churchcrmapi.identity.internal.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

public class UserNotFoundException extends NotFoundException {

    public UserNotFoundException(UUID id) {
        super("User", id);
    }
}
