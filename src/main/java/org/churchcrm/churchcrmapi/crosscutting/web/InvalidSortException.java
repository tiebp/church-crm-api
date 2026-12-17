package org.churchcrm.churchcrmapi.crosscutting.web;

import lombok.Getter;

import java.util.Set;

@Getter
public final class InvalidSortException extends ValidationException {
    private final Set<String> allowedFields;

    public InvalidSortException(String message) {
        this(message, Set.of());
    }

    public InvalidSortException(String message, Set<String> allowedFields){
        super(message);
        this.allowedFields = allowedFields;
    }
}