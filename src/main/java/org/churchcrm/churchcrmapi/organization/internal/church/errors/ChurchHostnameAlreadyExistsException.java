package org.churchcrm.churchcrmapi.organization.internal.church.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;

public class ChurchHostnameAlreadyExistsException extends ConflictException {

    public ChurchHostnameAlreadyExistsException(String hostname) {
        super("Church with this hostname already exists", "hostname", hostname);
    }
}
