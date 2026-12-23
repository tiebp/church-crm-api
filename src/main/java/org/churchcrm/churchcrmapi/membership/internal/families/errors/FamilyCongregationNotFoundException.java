package org.churchcrm.churchcrmapi.membership.internal.families.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

/**
 * Exception thrown when a referenced congregation does not exist in the caller's church.
 */
public class FamilyCongregationNotFoundException extends NotFoundException {

    public FamilyCongregationNotFoundException(UUID congregationId) {
        super("Congregation", congregationId);
    }
}
