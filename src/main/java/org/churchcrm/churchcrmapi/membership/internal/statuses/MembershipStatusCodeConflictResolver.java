package org.churchcrm.churchcrmapi.membership.internal.statuses;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;
import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.membership.CreateMembershipStatusDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Maps a unique membership status code constraint violation to a conflict exception.
 */
@Component
public class MembershipStatusCodeConflictResolver
        implements ConstraintViolationResolver<CreateMembershipStatusDto> {

    public static final String UNIQUE_CODE_INDEX = "idx_membership_statuses_unique_code_per_church";

    @Override
    public Optional<RuntimeException> mapConstraintViolation(
            DataIntegrityViolationException ex, CreateMembershipStatusDto dto) {
        String message = ex.getMostSpecificCause().getMessage();

        if (message != null && message.contains(UNIQUE_CODE_INDEX)) {
            return Optional.of(new ConflictException(
                    "Membership status with this code already exists in this church",
                    "code",
                    dto.code()));
        }

        return Optional.empty();
    }
}
