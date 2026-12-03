package org.churchcrm.churchcrmapi.membership.internal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.membership.CreatePersonDto;
import org.churchcrm.churchcrmapi.membership.PersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.PersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.SocialNetworkValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Service for Person operations.
 * Internal to the module.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
class PersonService {

    static final Set<String> ALLOWED_FAMILY_ROLES = Set.of("husband", "wife", "child", "other");

    private final PersonRepository repository;
    private final FamilyRepository familyRepository;
    private final MembershipStatusRepository membershipStatusRepository;
    private final MembershipStatusSeeder statusSeeder;
    private final PersonMapper mapper;

    /**
     * Creates a person inside an existing family in the caller's church.
     *
     * <p>Order matters: seeding first because the native seed query clears the
     * persistence context, then family and active-status resolution, then the
     * remaining business validation, and finally the person with its JSONB
     * social networks.</p>
     */
    @Transactional
    public PersonDto create(CreatePersonDto dto, UUID familyId, UUID churchId) {
        statusSeeder.seed(churchId);

        Family family = familyRepository.findById(familyId)
                .filter(candidate -> churchId.equals(candidate.getChurchId()))
                .orElseThrow(() -> new NotFoundException("Family", familyId));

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
        entity.setFamilyId(familyId);

        Person saved = repository.saveAndFlush(entity);

        log.info("Created Person: id={}, church={}", saved.getId(), churchId);

        return mapper.toDto(saved, family.getName(), status.getLabel());
    }

    private void validateBusinessRules(CreatePersonDto dto) {
        if (dto.familyRole() == null || !ALLOWED_FAMILY_ROLES.contains(dto.familyRole())) {
            throw new ValidationException(
                    "Invalid family role",
                    "familyRole",
                    "Family role must be one of husband, wife, child, other");
        }

        LocalDate today = LocalDate.now();
        if (dto.dateOfBirth() != null && dto.dateOfBirth().isAfter(today)) {
            throw new ValidationException(
                    "Invalid date of birth",
                    "dateOfBirth",
                    "Date of birth cannot be in the future");
        }

        PersonMembershipInfoDto membershipInfo = dto.membershipInfo();
        if (membershipInfo != null) {
            validateNotFuture(membershipInfo.baptismDate(), "membershipInfo.baptismDate",
                    "Baptism date cannot be in the future", today);
            validateNotFuture(membershipInfo.membershipDate(), "membershipInfo.membershipDate",
                    "Membership date cannot be in the future", today);
            validateNotFuture(membershipInfo.friendDate(), "membershipInfo.friendDate",
                    "Friend date cannot be in the future", today);
        }

        PersonContactInfoDto contactInfo = dto.contactInfo();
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
