package org.churchcrm.churchcrmapi.organization;

import java.util.Optional;
import java.util.UUID;

/**
 * Public organization-module lookup contract for church-scoped congregations.
 */
public interface OrganizationFacade {

    Optional<CongregationDto> findByIdAndChurchId(UUID id, UUID churchId);

    Optional<CongregationDto> findMainByChurchId(UUID churchId);
}
