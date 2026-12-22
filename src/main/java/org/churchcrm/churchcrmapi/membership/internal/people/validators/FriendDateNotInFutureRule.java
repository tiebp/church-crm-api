package org.churchcrm.churchcrmapi.membership.internal.people.validators;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRule;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.FriendDateInFutureException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

@Component
@Order(400)
public class FriendDateNotInFutureRule implements ValidationRule<PostPersonDto> {

    @Override
    public Optional<? extends ValidationException> validate(PostPersonDto target) {
        if (target.membershipInfo() == null) {
            return Optional.empty();
        }

        LocalDate friendDate = target.membershipInfo().friendDate();
        if (friendDate != null && friendDate.isAfter(LocalDate.now())) {
            return Optional.of(new FriendDateInFutureException());
        }
        return Optional.empty();
    }
}
