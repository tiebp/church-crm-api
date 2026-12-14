package org.churchcrm.churchcrmapi.membership.internal.people;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.PageResponse;
import org.churchcrm.churchcrmapi.crosscutting.web.PageableSortResolver;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.membership.*;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusRepository;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusSeeder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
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
    private final PersonMapper mapper;
    private final PersonSortResolver personSortResolver;

    /**
     * Creates a person inside an existing family in the caller's church.
     *
     * <p>Order matters: seeding first because the native seed query clears the
     * persistence context, then family and active-status resolution, then the
     * remaining business validation, and finally the person with its JSONB
     * social networks.</p>
     */
    @Transactional
    public PersonDto create(PostPersonDto dto, UUID churchId) {
        if (dto.familyId() == null) {
            throw new ValidationException(
                    "Invalid family",
                    "familyId",
                    "Family id is required");
        }

        statusSeeder.seed(churchId);

        Family family = familyRepository.findByChurchIdAndId(churchId, dto.familyId())
                .orElseThrow(() -> new FamilyNotFoundException(dto.familyId()));

        String statusCode = dto.membershipInfo() == null ? null : dto.membershipInfo().statusCode();
        MembershipStatus status = membershipStatusRepository
                .findByChurchIdAndCodeAndActiveTrue(churchId, statusCode)
                .orElseThrow(() -> new ValidationException(
                        "Invalid membership status",
                        "membershipInfo.statusCode",
                        "Membership status is not configured or is inactive for this church"));

        validateBusinessRules(dto);

        Person entity = mapper.toEntity(dto);
        entity.setChurchId(churchId);
        entity.setFamilyId(dto.familyId());

        Person saved = repository.saveAndFlush(entity);

        log.info("Created Person: id={}, church={}", saved.getId(), churchId);

        return mapper.toDto(saved, family.getName(), status.getLabel());
    }

    /**
     * Gets a person by id scoped to the caller's church.
     * Resolves the current family name and status label, including inactive
     * statuses. Returns 404 when the person does not exist or belongs to
     * another church.
     */
    public PersonDto getById(UUID id, UUID churchId) {
        Person person = repository.findByChurchIdAndId(churchId, id)
                .orElseThrow(() -> new PersonNotFoundException(id));

        String familyName = familyRepository.findByChurchIdAndId(churchId, person.getFamilyId())
                .map(Family::getName)
                .orElse(null);

        String statusCode = person.getMembershipInfo() == null
                ? null
                : person.getMembershipInfo().getStatusCode();

        String statusLabel = statusCode == null
                ? null
                : membershipStatusRepository.findByChurchIdAndCode(churchId, statusCode)
                        .map(MembershipStatus::getLabel)
                        .orElse(null);

        return mapper.toDto(person, familyName, statusLabel);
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

        List<PersonListItemDto> summaries = people
                .getContent()
                .stream()
                .map(mapper::toListItem)
                .toList();

        return PageResponse.of(summaries, people);
    }

    private void validateBusinessRules(PostPersonDto dto) {
        LocalDate today = LocalDate.now();
        if (dto.dateOfBirth() != null && dto.dateOfBirth().isAfter(today)) {
            throw new ValidationException(
                    "Invalid date of birth",
                    "dateOfBirth",
                    "Date of birth cannot be in the future");
        }

        PostPersonMembershipInfoDto membershipInfo = dto.membershipInfo();
        if (membershipInfo != null) {
            validateNotFuture(membershipInfo.baptismDate(), "membershipInfo.baptismDate",
                    "Baptism date cannot be in the future", today);
            validateNotFuture(membershipInfo.membershipDate(), "membershipInfo.membershipDate",
                    "Membership date cannot be in the future", today);
            validateNotFuture(membershipInfo.friendDate(), "membershipInfo.friendDate",
                    "Friend date cannot be in the future", today);
        }

        PostPersonContactInfoDto contactInfo = dto.contactInfo();
        if (contactInfo != null && contactInfo.socialNetwork() != null) {
            contactInfo.socialNetwork().forEach((networkCode, handle) -> {
                boolean validCode = networkCode != null
                        && SocialNetworkValidator.ALLOWED_CODES.contains(networkCode);
                boolean validHandle = handle != null
                        && !handle.isBlank()
                        && handle.length() <= SocialNetworkValidator.MAX_HANDLE_LENGTH;

                if (!validCode || !validHandle) {
                    throw new ValidationException(
                            "Invalid social network",
                            "contactInfo.socialNetwork",
                            "Social networks must use one of facebook, x, linkedin, instagram " +
                                    "and handles must be between 1 and 200 characters");
                }
            });
        }
    }

    private void validateNotFuture(LocalDate value, String field, String message, LocalDate today) {
        if (value != null && value.isAfter(today)) {
            throw new ValidationException("Invalid date", field, message);
        }
    }

}
