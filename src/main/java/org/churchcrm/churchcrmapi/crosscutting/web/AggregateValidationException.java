package org.churchcrm.churchcrmapi.crosscutting.web;

import java.util.List;

/**
 * Validation failure containing all field-level errors collected from a rule
 * evaluation.
 */
public final class AggregateValidationException extends ValidationException {

    public AggregateValidationException(List<ValidationError> errors) {
        super("Validation failed for one or more fields", errors);
    }
}
