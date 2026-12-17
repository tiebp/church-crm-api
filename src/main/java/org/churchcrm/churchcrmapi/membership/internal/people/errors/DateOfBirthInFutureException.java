package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class DateOfBirthInFutureException extends ValidationException {

    public DateOfBirthInFutureException() {
        super(
                "Invalid date of birth",
                "dateOfBirth",
                "Date of birth cannot be in the future");
    }
}
