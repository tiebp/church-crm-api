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
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyConflictException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNameAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyRosterSort;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilySortResolver;
import org.churchcrm.churchcrmapi.membership.internal.people.Person;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonRepository;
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
    private final PersonRepository personRepository;
    private final FamilyMapper mapper;
    private final FamilySortResolver familySortResolver;
    private final List<ConstraintViolationResolver<PostFamilyDto>> conflictResolvers;

    /**
     * Creates a family for the caller's church.
     * Pre-checks provide friendly conflicts; the flush maps unique-index races to 409.
     */
    @Transactional
    public FamilyDto create(PostFamilyDto dto, UUID churchId) {
        if (repository.existsByChurchIdAndNameIgnoreCase(churchId, dto.name())) {
            throw new FamilyNameAlreadyExistsException(dto.name());
        }

        Family entity = mapper.toEntity(dto);
        entity.setChurchId(churchId);

        Family saved = ConflictSafeSave.saveAndFlush(
                () -> repository.saveAndFlush(entity),
                dto,
                conflictResolvers,
                new FamilyConflictException());

        log.info("Created Family: id={}, church={}", saved.getId(), churchId);

        return mapper.toDto(saved, List.of());
    }

    /**
     * Gets a family by id scoped to the caller's church, including its roster.
     * The family and its SQL-ordered roster are loaded in two church-scoped queries.
     * Returns 404 when the family does not exist or belongs to another church.
     */
    public FamilyDto getById(UUID id, UUID churchId) {
        Family family = repository.findByChurchIdAndId(churchId, id)
                .orElseThrow(() -> new FamilyNotFoundException(id));
        List<Person> roster = personRepository.findByChurchIdAndFamilyId(
                churchId,
                family.getId(),
                FamilyRosterSort.ORDER);

        return mapper.toDto(family, roster);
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
