package org.churchcrm.churchcrmapi.membership.internal.families.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

/**
 * Exception thrown when a family is not found or when a user attempts to
 * access a family that belongs to another church.
 *
 * <p>Both cases return HTTP 404 to prevent leaking resource existence
 * (ADR-0005).</p>
 */
public class FamilyNotFoundException extends NotFoundException {

    public FamilyNotFoundException(UUID id) {
        super("Family", id);
    }
}
