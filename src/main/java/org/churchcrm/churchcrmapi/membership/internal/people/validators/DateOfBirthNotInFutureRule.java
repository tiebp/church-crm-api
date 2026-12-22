package org.churchcrm.churchcrmapi.membership.internal.people.validators;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRule;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.DateOfBirthInFutureException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

@Component
@Order(100)
public class DateOfBirthNotInFutureRule implements ValidationRule<PostPersonDto> {

    @Override
    public Optional<? extends ValidationException> validate(PostPersonDto target) {
        LocalDate dateOfBirth = target.dateOfBirth();
        if (dateOfBirth != null && dateOfBirth.isAfter(LocalDate.now())) {
            return Optional.of(new DateOfBirthInFutureException());
        }
        return Optional.empty();
    }
}
