package org.churchcrm.churchcrmapi.crosscutting.web;

import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

/**
 * Resolves a data integrity violation through the first matching typed resolver.
 */
public final class ConstraintViolationExceptionResolver {

    private ConstraintViolationExceptionResolver() {
    }

    public static <D> Optional<RuntimeException> resolve(
            DataIntegrityViolationException ex,
            D dto,
            List<? extends ConstraintViolationResolver<D>> resolvers) {

        for (ConstraintViolationResolver<D> resolver : resolvers) {
            Optional<RuntimeException> resolved = resolver.mapConstraintViolation(ex, dto);
            if (resolved.isPresent()) {
                return resolved;
            }
        }

        return Optional.empty();
    }
}
