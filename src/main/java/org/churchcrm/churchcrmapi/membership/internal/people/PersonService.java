package org.churchcrm.churchcrmapi.membership.internal.people;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.PageResponse;
import org.churchcrm.churchcrmapi.crosscutting.web.PageableSortResolver;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRule;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRuleResolver;
import org.churchcrm.churchcrmapi.membership.*;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.*;
import org.churchcrm.churchcrmapi.membership.internal.people.resolvers.PersonSortResolver;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleRepository;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleSeeder;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusRepository;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusSeeder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for Person operations.
 * Internal to the module.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class PersonService {

    private final PersonRepository repository;
    private final FamilyRepository familyRepository;
    private final MembershipStatusRepository membershipStatusRepository;
    private final MembershipStatusSeeder statusSeeder;
    private final FamilyRoleRepository familyRoleRepository;
    private final FamilyRoleSeeder familyRoleSeeder;
    private final PersonMapper mapper;
    private final PersonSortResolver personSortResolver;
    private final List<ValidationRule<PostPersonDto>> validationRules;

    /**
     * Creates a person inside an existing family in the caller's church.
     *
     * <p>Input validation rules run before any database work. Seeding runs
     * before family and active-status resolution because the native seed query
     * clears the persistence context; the person is persisted last with its
     * JSONB social networks.</p>
     */
    @Transactional
    public PersonDto create(PostPersonDto dto, UUID churchId) {
        ValidationRuleResolver.validateAggregated(dto, validationRules);

        statusSeeder.seed(churchId);
        familyRoleSeeder.seed(churchId);

        Family family = familyRepository.findByChurchIdAndId(churchId, dto.familyId())
                .orElseThrow(() -> new FamilyNotFoundException(dto.familyId()));

        String statusCode = dto.membershipInfo() == null ? null : dto.membershipInfo().statusCode();
        MembershipStatus status = membershipStatusRepository
                .findByChurchIdAndCodeAndActiveTrue(churchId, statusCode)
                .orElseThrow(InvalidMembershipStatusException::new);

        FamilyRole familyRole = familyRoleRepository
                .findByChurchIdAndCodeAndActiveTrue(churchId, dto.familyRole())
                .orElseThrow(InvalidFamilyRoleException::new);

        Person entity = mapper.toEntity(dto);
        entity.setChurchId(churchId);
        entity.setFamily(family);
        entity.setFamilyRoleConfig(familyRole);
        entity.setMembershipStatus(status);

        Person saved = repository.saveAndFlush(entity);

        log.info("Created Person: id={}, church={}", saved.getId(), churchId);

        return mapper.toDto(saved);
    }

    /**
     * Gets a person by id scoped to the caller's church.
     * Family name and status label (including inactive statuses) are loaded
     * through the repository entity graph in a single query. Returns 404 when
     * the person does not exist or belongs to another church.
     */
    public PersonDto getById(UUID id, UUID churchId) {
        Person person = repository.findByChurchIdAndId(churchId, id)
                .orElseThrow(() -> new PersonNotFoundException(id));

        return mapper.toDto(person);
    }

    /**
     * Searches people in the caller's church. Family names and status labels
     * are loaded through the repository entity graph, so the page needs no
     * follow-up lookups.
     */
    public PageResponse<PersonListItemDto> search(PersonSearchFilter filter, Pageable pageable, UUID churchId) {
        pageable = PageableSortResolver.resolve(pageable, personSortResolver);

        Page<Person> people = repository.findAll(
                mapper.toSpecification(filter, churchId),
                pageable);

        return PageResponse.from(people.map(mapper::toListItem));
    }

}
