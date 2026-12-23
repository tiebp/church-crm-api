package org.churchcrm.churchcrmapi.organization.internal.congregation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.ConflictSafeSave;
import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.CongregationSummaryDto;
import org.churchcrm.churchcrmapi.organization.PostCongregationDto;
import org.churchcrm.churchcrmapi.organization.internal.church.Church;
import org.churchcrm.churchcrmapi.organization.internal.church.ChurchRepository;
import org.churchcrm.churchcrmapi.organization.internal.church.errors.ChurchNotFoundException;
import org.churchcrm.churchcrmapi.organization.internal.congregation.errors.CongregationConflictException;
import org.churchcrm.churchcrmapi.organization.internal.congregation.errors.CongregationNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for church-scoped congregation operations and directory lookups.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CongregationService {

    private final CongregationRepository repository;
    private final ChurchRepository churchRepository;
    private final CongregationMapper mapper;
    private final List<ConstraintViolationResolver<PostCongregationDto>> conflictResolvers;

    /**
     * Creates a non-main congregation for the caller's church.
     */
    @Transactional
    public CongregationDto create(PostCongregationDto dto, UUID organizationId) {
        Church church = churchRepository.findById(organizationId)
                .orElseThrow(() -> new ChurchNotFoundException(organizationId));

        Congregation entity = mapper.toEntity(dto);
        entity.setChurch(church);
        entity.setIsMain(false);

        Congregation saved = ConflictSafeSave.saveAndFlush(
                () -> repository.saveAndFlush(entity),
                dto,
                conflictResolvers,
                new CongregationConflictException());

        log.info("Created Congregation: id={}, church={}", saved.getId(), organizationId);

        return mapper.toDto(saved);
    }

    /**
     * Lists congregations for the caller's church, main first then by name and id.
     */
    public List<CongregationSummaryDto> list(UUID organizationId) {
        return repository.findByChurchIdOrderByIsMainDescNameAscIdAsc(organizationId)
                .stream()
                .map(mapper::toSummary)
                .toList();
    }

    /**
     * Gets a congregation by id scoped to the caller's church.
     */
    public CongregationDto getById(UUID id, UUID organizationId) {
        return repository.findByChurchIdAndId(organizationId, id)
                .map(mapper::toDto)
                .orElseThrow(() -> new CongregationNotFoundException(id));
    }

    // @Override
    public Optional<CongregationDto> findByIdAndChurchId(UUID id, UUID churchId) {
        return repository.findByChurchIdAndId(churchId, id)
                .map(mapper::toDto);
    }

    // @Override
    public Optional<CongregationDto> findMainByChurchId(UUID churchId) {
        return repository.findByChurchIdAndIsMainTrue(churchId)
                .map(mapper::toDto);
    }
}
