package org.churchcrm.churchcrmapi.membership.internal.people.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;

public class InvalidSocialNetworkException extends ValidationException {

    public InvalidSocialNetworkException() {
        super(
                "Invalid social network",
                "contactInfo.socialNetwork",
                "Social networks must use one of facebook, x, linkedin, instagram " +
                        "and handles must be between 1 and 200 characters");
    }
}
