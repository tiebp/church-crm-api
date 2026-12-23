package org.churchcrm.churchcrmapi.membership.internal.roles.resolvers;

import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.membership.CreateFamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.internal.roles.errors.FamilyRoleCodeAlreadyExistsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Maps a unique family role code constraint violation to a conflict exception.
 */
@Component
public class FamilyRoleCodeConflictResolver
        implements ConstraintViolationResolver<CreateFamilyRoleDto> {

    public static final String UNIQUE_CODE_INDEX = "idx_family_roles_unique_code_per_church";

    @Override
    public Optional<RuntimeException> mapConstraintViolation(
            DataIntegrityViolationException ex, CreateFamilyRoleDto dto) {
        String message = ex.getMostSpecificCause().getMessage();

        if (message != null && message.contains(UNIQUE_CODE_INDEX)) {
            return Optional.of(new FamilyRoleCodeAlreadyExistsException(dto.code()));
        }

        return Optional.empty();
    }
}
