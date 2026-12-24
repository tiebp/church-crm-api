package org.churchcrm.churchcrmapi.membership.internal.families;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.ConflictSafeSave;
import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.crosscutting.web.PageResponse;
import org.churchcrm.churchcrmapi.crosscutting.web.PageableSortResolver;
import org.churchcrm.churchcrmapi.membership.FamilyDto;
import org.churchcrm.churchcrmapi.membership.FamilySearchFilter;
import org.churchcrm.churchcrmapi.membership.FamilySummaryDto;
import org.churchcrm.churchcrmapi.membership.PatchFamilyDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyConflictException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyCongregationNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyMainCongregationNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNameAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyRosterSort;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilySortResolver;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.OrganizationFacade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for Family operations.
 * Internal to the module.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class FamilyService {

    private final FamilyRepository repository;
    private final FamilyMapper mapper;
    private final FamilySortResolver familySortResolver;
    private final OrganizationFacade organizationFacade;
    private final List<ConstraintViolationResolver<PostFamilyDto>> conflictResolvers;
    private final List<ConstraintViolationResolver<PatchFamilyDto>> patchConflictResolvers;

    /**
     * Creates a family for the caller's church.
     * Pre-checks provide friendly conflicts; the flush maps unique-index races to 409.
     */
    @Transactional
    public FamilyDto create(PostFamilyDto dto, UUID churchId) {
        if (repository.existsByChurchIdAndNameIgnoreCase(churchId, dto.name())) {
            throw new FamilyNameAlreadyExistsException(dto.name());
        }

        UUID congregationId = resolveCreationCongregation(dto.congregationId(), churchId);

        Family entity = mapper.toEntity(dto);
        entity.setChurchId(churchId);
        entity.setCongregationId(congregationId);

        Family saved = ConflictSafeSave.saveAndFlush(
                () -> repository.saveAndFlush(entity),
                dto,
                conflictResolvers,
                new FamilyConflictException());

        log.info("Created Family: id={}, church={}, congregation={}", saved.getId(), churchId, congregationId);

        return mapper.toDto(saved, saved.getPeople());
    }

    private UUID resolveCreationCongregation(UUID congregationId, UUID churchId) {
        if (congregationId != null) {
            return organizationFacade.findByIdAndChurchId(congregationId, churchId)
                    .map(CongregationDto::id)
                    .orElseThrow(() -> new FamilyCongregationNotFoundException(congregationId));
        }

        return organizationFacade.findMainByChurchId(churchId)
                .map(CongregationDto::id)
                .orElseThrow(() -> {
                    log.error("No main congregation found for church: {}", churchId);
                    return new FamilyMainCongregationNotFoundException(churchId);
                });
    }

    /**
     * Gets a family by id scoped to the caller's church, including its roster.
     * The family and its SQL-ordered roster are loaded through the repository
     * EntityGraph in one church-scoped query.
     * Returns 404 when the family does not exist or belongs to another church.
     */
    public FamilyDto getById(UUID id, UUID churchId) {
        Family family = repository.findByChurchIdAndId(churchId, id, FamilyRosterSort.FAMILY_ORDER)
                .orElseThrow(() -> new FamilyNotFoundException(id));
        return mapper.toDto(family, family.getPeople());
    }

    /**
     * Updates a family's required name and optional congregation within the caller's church.
     * A patch whose supplied values match the current state returns the existing detail
     * without saving so audit fields do not change.
     */
    @Transactional
    public FamilyDto update(UUID id, PatchFamilyDto dto, UUID churchId) {
        Family family = repository.findByChurchIdAndId(churchId, id, FamilyRosterSort.FAMILY_ORDER)
                .orElseThrow(() -> new FamilyNotFoundException(id));

        UUID requestedCongregationId = dto.congregationId();
        boolean nameChanged = !dto.name().equals(family.getName());
        boolean congregationChanged = requestedCongregationId != null
                && !requestedCongregationId.equals(family.getCongregationId());

        if (!nameChanged && !congregationChanged) {
            return mapper.toDto(family, family.getPeople());
        }

        if (nameChanged
                && repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, dto.name(), id)) {
            throw new FamilyNameAlreadyExistsException(dto.name());
        }

        UUID resolvedCongregationId = !congregationChanged
                ? family.getCongregationId()
                : organizationFacade.findByIdAndChurchId(requestedCongregationId, churchId)
                    .map(CongregationDto::id)
                    .orElseThrow(() -> new FamilyCongregationNotFoundException(requestedCongregationId));

        family.setName(dto.name());
        family.setCongregationId(resolvedCongregationId);

        Family saved = ConflictSafeSave.saveAndFlush(
                () -> repository.saveAndFlush(family),
                dto,
                patchConflictResolvers,
                new FamilyConflictException());

        log.info("Updated Family: id={}, church={}", saved.getId(), churchId);

        return mapper.toDto(saved, saved.getPeople());
    }

    /**
     * Searches families in the caller's church.
     * Matches the family name case-insensitively and returns query-shaped summaries.
     */
    public PageResponse<FamilySummaryDto> search(FamilySearchFilter filter, Pageable pageable, UUID churchId) {
        pageable = PageableSortResolver.resolve(pageable, familySortResolver);

        Page<Family> families = repository.findAll(
                mapper.toSpecification(filter, churchId),
                pageable);

        return PageResponse.from(families.map(mapper::toSummary));
    }
}
