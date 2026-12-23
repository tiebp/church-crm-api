package org.churchcrm.churchcrmapi.membership.internal.roles.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

/**
 * Exception thrown when a family role is not found or when a user attempts to
 * access a role that belongs to another church.
 *
 * <p>Both cases return HTTP 404 to prevent leaking resource existence
 * (ADR-0005).</p>
 */
public class FamilyRoleNotFoundException extends NotFoundException {

    public FamilyRoleNotFoundException(UUID id) {
        super("FamilyRole", id);
    }
}
