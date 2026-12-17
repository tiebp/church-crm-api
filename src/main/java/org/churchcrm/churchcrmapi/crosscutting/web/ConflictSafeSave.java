package org.churchcrm.churchcrmapi.crosscutting.web;

import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.function.Supplier;

/**
 * Saves an entity and maps constraint violations through typed resolvers.
 */
public final class ConflictSafeSave {

    private ConflictSafeSave() {
    }

    public static <D, T> T saveAndFlush(
            Supplier<T> save,
            D dto,
            List<? extends ConstraintViolationResolver<D>> resolvers,
            RuntimeException fallback) {

        try {
            return save.get();
        } catch (DataIntegrityViolationException ex) {
            throw ConstraintViolationExceptionResolver
                    .resolve(ex, dto, resolvers)
                    .orElse(fallback);
        }
    }
}
