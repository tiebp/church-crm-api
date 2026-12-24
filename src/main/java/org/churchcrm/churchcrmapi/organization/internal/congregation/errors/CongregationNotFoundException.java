package org.churchcrm.churchcrmapi.organization.internal.congregation.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

/**
 * Exception thrown when a congregation is not found or belongs to another church.
 */
public class CongregationNotFoundException extends NotFoundException {

    public CongregationNotFoundException(UUID id) {
        super("Congregation", id);
    }
}
