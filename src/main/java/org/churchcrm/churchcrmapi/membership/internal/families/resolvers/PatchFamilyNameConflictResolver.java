package org.churchcrm.churchcrmapi.membership.internal.families.resolvers;

import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.membership.PatchFamilyDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Maps a unique family name constraint violation on update to a conflict exception.
 */
@Component
public class PatchFamilyNameConflictResolver implements ConstraintViolationResolver<PatchFamilyDto> {

    @Override
    public Optional<RuntimeException> mapConstraintViolation(
            DataIntegrityViolationException ex, PatchFamilyDto dto) {
        return FamilyNameConflictResolver.mapNameConflict(ex, dto.name());
    }
}
