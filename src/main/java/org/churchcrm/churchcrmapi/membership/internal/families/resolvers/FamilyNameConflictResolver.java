package org.churchcrm.churchcrmapi.membership.internal.families.resolvers;

import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNameAlreadyExistsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Maps a unique family name constraint violation on create to a conflict exception.
 */
@Component
public class FamilyNameConflictResolver implements ConstraintViolationResolver<PostFamilyDto> {

    public static final String UNIQUE_NAME_INDEX = "idx_families_unique_name_per_church";

    @Override
    public Optional<RuntimeException> mapConstraintViolation(
            DataIntegrityViolationException ex, PostFamilyDto dto) {
        return mapNameConflict(ex, dto.name());
    }

    static Optional<RuntimeException> mapNameConflict(
            DataIntegrityViolationException ex, String name) {
        String message = ex.getMostSpecificCause().getMessage();

        if (message != null && message.contains(UNIQUE_NAME_INDEX)) {
            return Optional.of(new FamilyNameAlreadyExistsException(name));
        }

        return Optional.empty();
    }
}
