package org.churchcrm.churchcrmapi.crosscutting.web;

import java.util.Optional;

/**
 * A single domain validation rule for a target type.
 *
 * <p>Rules return a typed validation exception when the target violates the
 * rule, or {@link Optional#empty()} when it passes. The resolver evaluates
 * rules in list order and either aggregates field-level validation failures
 * or fails fast.</p>
 */
@FunctionalInterface
public interface ValidationRule<T> {

    Optional<? extends ValidationException> validate(T target);
}
