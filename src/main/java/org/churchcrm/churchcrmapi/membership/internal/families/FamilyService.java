package org.churchcrm.churchcrmapi.membership.internal.families;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;
import org.churchcrm.churchcrmapi.crosscutting.web.PageResponse;
import org.churchcrm.churchcrmapi.crosscutting.web.PageableSortResolver;
import org.churchcrm.churchcrmapi.membership.FamilyDto;
import org.churchcrm.churchcrmapi.membership.FamilySearchFilter;
import org.churchcrm.churchcrmapi.membership.FamilySummaryDto;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonMapper;
import org.springframework.dao.DataIntegrityViolationException;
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

    public static final String UNIQUE_NAME_INDEX = "idx_families_unique_name_per_church";

    private final FamilyRepository repository;
    private final FamilyMapper mapper;
    private final PersonMapper personMapper;
    private final FamilySortResolver familySortResolver;

    /**
     * Creates a family for the caller's church.
     * Pre-checks provide friendly conflicts; the flush maps unique-index races to 409.
     */
    @Transactional
    public FamilyDto create(PostFamilyDto dto, UUID churchId) {
        if (repository.existsByChurchIdAndNameIgnoreCase(churchId, dto.name())) {
            throw new ConflictException(
                    "Family with this name already exists in this church",
                    "name",
                    dto.name()
            );
        }

        Family entity = mapper.toEntity(dto);
        entity.setChurchId(churchId);

        try {
            entity = repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw mapConstraintViolation(ex, dto);
        }

        log.info("Created Family: id={}, church={}", entity.getId(), churchId);

        return mapper.toDto(entity, List.of());
    }

    /**
     * Gets a family by id scoped to the caller's church, including its roster.
     * Returns 404 when the family does not exist or belongs to another church.
     */
    public FamilyDto getById(UUID id, UUID churchId) {
        Family family = repository.findWithRosterByChurchIdAndId(churchId, id)  
                .orElseThrow(() -> new FamilyNotFoundException(id));

        List<PersonDto> roster = family.getPeople().stream()
                .sorted(PersonMapper.ROSTER_ORDER)
                .map(person -> personMapper.toDto(person, family.getName()))
                .toList();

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

    private ConflictException mapConstraintViolation(DataIntegrityViolationException ex, PostFamilyDto dto) {
        String message = ex.getMostSpecificCause().getMessage();

        if (message != null && message.contains(UNIQUE_NAME_INDEX)) {
            return new ConflictException(
                    "Family with this name already exists in this church",
                    "name",
                    dto.name()
            );
        }

        return new ConflictException("Family conflicts with an existing record", ex);
    }
}
