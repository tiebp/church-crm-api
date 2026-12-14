package org.churchcrm.churchcrmapi.membership.internal.people;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.crosscutting.utils.StringUtils;
import org.churchcrm.churchcrmapi.crosscutting.web.GenericConjunction;
import org.churchcrm.churchcrmapi.membership.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.jpa.domain.Specification;

import java.util.Comparator;
import java.util.UUID;

/**
 * MapStruct mapper for Person.
 */
@Mapper(componentModel = "spring")
public interface PersonMapper {

    Comparator<Person> ROSTER_ORDER = Comparator
            .comparingInt((Person person) -> person.getFamilyRole() == null
                    ? 4
                    : person.getFamilyRole().sortOrder())
            .thenComparing(
                    person -> person.getName() == null ? null : person.getName().getLastName(),
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
            .thenComparing(
                    person -> person.getName() == null ? null : person.getName().getFirstName(),
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
            .thenComparing(Person::getId, Comparator.nullsLast(UUID::compareTo));

    /**
     * Converts the create request to an entity.
     * Ignores server-controlled fields (id, audit, churchId).
     * The family id is mapped from the request; the service resolves and
     * verifies the family before persisting.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "audit", ignore = true)
    @Mapping(target = "churchId", ignore = true)
    @Mapping(target = "family", ignore = true)
    @Mapping(target = "membershipStatus", ignore = true)
    Person toEntity(PostPersonDto dto);

    PersonName toName(PostPersonNameDto dto);

    default FamilyRole toFamilyRole(FamilyRoleDto role) {
        return role == null ? null : FamilyRole.fromCode(role.code());
    }

    default FamilyRoleDto toFamilyRoleDto(FamilyRole role) {
        return role == null ? null : FamilyRoleDto.fromCode(role.code());
    }

    default Specification<Person> toSpecification(PersonSearchFilter filter, UUID churchId) {
        Specification<Person> specification = GenericConjunction.conjunction();
        return Specification
                .where(specification)
                .and(PersonSpecification.byChurchId(churchId))
                .and(PersonSpecification.byName(
                        StringUtils.normalize(filter.name())))
                .and(PersonSpecification.byFamilyId(filter.familyId()))
                .and(PersonSpecification.byFamilyRole(toFamilyRole(filter.familyRole())))
                .and(PersonSpecification.byStatusCode(
                        StringUtils.normalize(filter.statusCode())));
    }

    @Mapping(target = "socialNetworks", source = "socialNetwork")
    PersonContactInfo toContactInfo(PostPersonContactInfoDto dto);

    PersonMembershipInfo toMembershipInfo(PostPersonMembershipInfoDto dto);

    PersonNameDto toNameDto(PersonName name);

    @Mapping(target = "socialNetwork", source = "socialNetworks")
    PersonContactInfoDto toContactInfoDto(PersonContactInfo contactInfo);

    /**
     * Converts entity to DTO using the resolved family name and joined status label.
     */
    default PersonDto toDto(Person entity, String familyName) {
        if (entity == null) {
            return null;
        }

        String statusLabel = entity.getMembershipStatus() == null
                ? null
                : entity.getMembershipStatus().getLabel();

        return toDto(entity, familyName, statusLabel);
    }

    /**
     * Converts entity to DTO using the resolved family name and status label.
     */
    default PersonDto toDto(Person entity, String familyName, String statusLabel) {
        if (entity == null) {
            return null;
        }

        PersonContactInfoDto contactInfo = toContactInfoDto(entity.getContactInfo());
        PersonMembershipInfoDto membershipInfo = toMembershipInfoDto(entity.getMembershipInfo(), statusLabel);
        Audit audit = entity.getAudit();

        return new PersonDto(
                entity.getId(),
                entity.getChurchId(),
                entity.getFamilyId(),
                familyName,
                toNameDto(entity.getName()),
                toFamilyRoleDto(entity.getFamilyRole()),
                entity.getDateOfBirth(),
                contactInfo,
                membershipInfo,
                audit == null ? null : audit.getCreatedBy(),
                audit == null ? null : audit.getCreatedAt(),
                audit == null ? null : audit.getUpdatedBy(),
                audit == null ? null : audit.getUpdatedAt());
    }

    /**
     * Converts an entity to the person list read model using the joined
     * family and membership status.
     */
    default PersonListItemDto toListItem(Person entity) {
        if (entity == null) {
            return null;
        }

        String familyName = entity.getFamily() == null ? null : entity.getFamily().getName();
        String statusLabel = entity.getMembershipStatus() == null
                ? null
                : entity.getMembershipStatus().getLabel();

        return toListItem(entity, familyName, statusLabel);
    }

    /**
     * Converts entity to the person list read model using the resolved
     * family name and status label.
     */
    default PersonListItemDto toListItem(Person entity, String familyName, String statusLabel) {
        if (entity == null) {
            return null;
        }

        PersonMembershipInfo membershipInfo = entity.getMembershipInfo();
        PersonListMembershipInfoDto listMembershipInfo = membershipInfo == null
                ? null
                : new PersonListMembershipInfoDto(membershipInfo.getStatusCode(), statusLabel);

        return new PersonListItemDto(
                entity.getId(),
                toNameDto(entity.getName()),
                entity.getFamilyId(),
                familyName,
                toFamilyRoleDto(entity.getFamilyRole()),
                entity.getDateOfBirth(),
                listMembershipInfo);
    }

    default PersonMembershipInfoDto toMembershipInfoDto(
            PersonMembershipInfo membershipInfo,
            String statusLabel) {
        if (membershipInfo == null) {
            return null;
        }

        return new PersonMembershipInfoDto(
                membershipInfo.getStatusCode(),
                membershipInfo.getBaptismDate(),
                membershipInfo.getMembershipDate(),
                membershipInfo.getFriendDate(),
                statusLabel);
    }
}
