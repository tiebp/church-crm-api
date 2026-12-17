package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

/**
 * Exception thrown when a person is not found or when a user attempts to
 * access a person that belongs to another church.
 *
 * <p>Both cases return HTTP 404 to prevent leaking resource existence
 * (ADR-0005).</p>
 */
public class PersonNotFoundException extends NotFoundException {

    public PersonNotFoundException(UUID id) {
        super("Person", id);
    }
}
