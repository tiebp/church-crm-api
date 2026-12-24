package org.churchcrm.churchcrmapi.organization.internal.congregation.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

/**
 * Fallback conflict exception for congregation persistence failures.
 */
public class CongregationConflictException extends ConflictException {

    public CongregationConflictException() {
        super("Congregation conflicts with an existing record");
    }
}
