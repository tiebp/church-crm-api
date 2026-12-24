package org.churchcrm.churchcrmapi.organization.internal.church;

import org.churchcrm.churchcrmapi.organization.ChurchDto;
import org.churchcrm.churchcrmapi.organization.CreateChurchDto;

import java.util.UUID;

public interface IChurchService {
    ChurchDto createChurch(CreateChurchDto dto);
    ChurchDto getChurchById(UUID churchId, UUID organizationId);
}
