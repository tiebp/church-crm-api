package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class BaptismDateInFutureException extends ValidationException {

    public BaptismDateInFutureException() {
        super(
                "Invalid date",
                "membershipInfo.baptismDate",
                "Baptism date cannot be in the future");
    }
}
