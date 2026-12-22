package org.churchcrm.churchcrmapi.crosscutting.web;

/**
 * A single field-level validation error.
 */
public record ValidationError(String field, String message) {
}
