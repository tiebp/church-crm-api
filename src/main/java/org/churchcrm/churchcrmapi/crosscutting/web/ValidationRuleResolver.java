package org.churchcrm.churchcrmapi.crosscutting.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Evaluates validation rules in order.
 */
public final class ValidationRuleResolver {

    private ValidationRuleResolver() {
    }

    /**
     * Evaluates rules in order and throws the first returned exception.
     *
     * @param target the DTO to validate
     * @param rules ordered validation rules
     */
    public static <T> void validateFailFast(
            T target,
            List<? extends ValidationRule<T>> rules) {

        for (ValidationRule<T> rule : rules) {
            Optional<? extends ValidationException> exception = rule.validate(target);
            if (exception.isPresent()) {
                throw exception.get();
            }
        }
    }

    /**
     * Evaluates all rules, aggregates field-level validation failures, and
     * throws fieldless validation failures immediately.
     *
     * <p>A single field-level validation failure is rethrown unchanged.
     * Multiple failures are combined into an
     * {@link AggregateValidationException}. Unexpected runtime exceptions
     * thrown by a rule propagate immediately.</p>
     *
     * @param target the DTO to validate
     * @param rules ordered validation rules
     */
    public static <T> void validateAggregated(
            T target,
            List<? extends ValidationRule<T>> rules) {

        List<ValidationException> validationFailures = new ArrayList<>();

        for (ValidationRule<T> rule : rules) {
            Optional<? extends ValidationException> exception = rule.validate(target);
            if (exception.isEmpty()) {
                continue;
            }

            ValidationException failure = exception.get();
            if (!failure.getErrors().isEmpty()) {
                validationFailures.add(failure);
                continue;
            }

            throw failure;
        }

        if (validationFailures.size() == 1) {
            throw validationFailures.getFirst();
        }

        if (!validationFailures.isEmpty()) {
            throw new AggregateValidationException(validationFailures.stream()
                    .flatMap(exception -> exception.getErrors().stream())
                    .toList());
        }
    }
}
