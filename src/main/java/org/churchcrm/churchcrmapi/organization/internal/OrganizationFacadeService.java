package org.churchcrm.churchcrmapi.organization.internal;

import lombok.AllArgsConstructor;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.OrganizationFacade;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationService;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@AllArgsConstructor
@Service
public class OrganizationFacadeService implements OrganizationFacade {

    private final CongregationService congregationService;

    @Override
    public Optional<CongregationDto> findByIdAndChurchId(UUID id, UUID churchId) {
        return congregationService.findByIdAndChurchId(id, churchId);
    }

    @Override
    public Optional<CongregationDto> findMainByChurchId(UUID churchId) {
        return congregationService.findMainByChurchId(churchId);
    }
}
