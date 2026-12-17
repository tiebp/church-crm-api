package org.churchcrm.churchcrmapi.membership.internal.statuses;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;
import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.membership.CreateMembershipStatusDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Maps a single default membership status constraint violation to a conflict exception.
 */
@Component
public class MembershipStatusDefaultConflictResolver
        implements ConstraintViolationResolver<CreateMembershipStatusDto> {

    public static final String ONE_DEFAULT_INDEX = "idx_membership_statuses_one_default_per_church";

    @Override
    public Optional<RuntimeException> mapConstraintViolation(
            DataIntegrityViolationException ex, CreateMembershipStatusDto dto) {
        String message = ex.getMostSpecificCause().getMessage();

        if (message != null && message.contains(ONE_DEFAULT_INDEX)) {
            return Optional.of(new ConflictException(
                    "A default membership status already exists in this church",
                    "isDefault",
                    true));
        }

        return Optional.empty();
    }
}
