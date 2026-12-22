package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class FriendDateInFutureException extends ValidationException {

    public FriendDateInFutureException() {
        super(
                "Invalid date",
                "membershipInfo.friendDate",
                "Friend date cannot be in the future");
    }
}
