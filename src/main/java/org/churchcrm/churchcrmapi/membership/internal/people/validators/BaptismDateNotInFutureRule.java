package org.churchcrm.churchcrmapi.membership.internal.people.validators;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRule;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.BaptismDateInFutureException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

@Component
@Order(200)
public class BaptismDateNotInFutureRule implements ValidationRule<PostPersonDto> {

    @Override
    public Optional<? extends ValidationException> validate(PostPersonDto target) {
        if (target.membershipInfo() == null) {
            return Optional.empty();
        }

        LocalDate baptismDate = target.membershipInfo().baptismDate();
        if (baptismDate != null && baptismDate.isAfter(LocalDate.now())) {
            return Optional.of(new BaptismDateInFutureException());
        }
        return Optional.empty();
    }
}
