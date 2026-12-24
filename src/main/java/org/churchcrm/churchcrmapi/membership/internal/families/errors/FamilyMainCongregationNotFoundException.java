package org.churchcrm.churchcrmapi.membership.internal.families.errors;

import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;

import java.util.UUID;

/**
 * Exception thrown when a church has no main congregation to default a family to.
 */
public class FamilyMainCongregationNotFoundException extends NotFoundException {

    public FamilyMainCongregationNotFoundException(UUID churchId) {
        super(
                "Main congregation not found for church: " + churchId,
                "Main congregation",
                churchId);
    }
}
