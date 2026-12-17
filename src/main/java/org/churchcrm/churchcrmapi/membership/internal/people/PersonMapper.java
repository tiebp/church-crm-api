package org.churchcrm.churchcrmapi.membership.internal.people;

import org.churchcrm.churchcrmapi.crosscutting.utils.StringUtils;
import org.churchcrm.churchcrmapi.crosscutting.web.GenericConjunction;
import org.churchcrm.churchcrmapi.membership.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.jpa.domain.Specification;

import java.util.Comparator;
import java.util.List;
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
     * Ignores server-controlled fields (id, audit, churchId, family, membershipStatus).
     * The service resolves and verifies the family and status before persisting.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "audit", ignore = true)
    @Mapping(target = "churchId", ignore = true)
    @Mapping(target = "family", ignore = true)
    @Mapping(target = "membershipStatus", ignore = true)
    Person toEntity(PostPersonDto dto);

    PersonName toName(PostPersonNameDto dto);

    PersonNameDto toNameDto(PersonName name);

    FamilyRole toFamilyRole(FamilyRoleDto role);

    FamilyRoleDto toFamilyRoleDto(FamilyRole role);

    @Mapping(target = "socialNetworks", source = "socialNetwork")
    PersonContactInfo toContactInfo(PostPersonContactInfoDto dto);

    @Mapping(target = "socialNetwork", source = "socialNetworks")
    PersonContactInfoDto toContactInfoDto(PersonContactInfo contactInfo);

    PersonMembershipInfo toMembershipInfo(PostPersonMembershipInfoDto dto);

    /**
     * Converts entity to DTO using the joined family and membership status.
     */
    @Mapping(target = "familyName", source = "family.name")
    @Mapping(target = "membershipInfo", source = "entity",
            conditionExpression = "java(entity.getMembershipInfo() != null)")
    @Mapping(target = "createdBy", source = "audit.createdBy")
    @Mapping(target = "createdAt", source = "audit.createdAt")
    @Mapping(target = "updatedBy", source = "audit.updatedBy")
    @Mapping(target = "updatedAt", source = "audit.updatedAt")
    PersonDto toDto(Person entity);

    /**
     * Converts entity to the person list read model using the joined
     * family and membership status.
     */
    @Mapping(target = "familyName", source = "family.name")
    @Mapping(target = "membershipInfo", source = "entity",
            conditionExpression = "java(entity.getMembershipInfo() != null)")
    PersonListItemDto toListItem(Person entity);

    @Mapping(target = ".", source = "membershipInfo")
    @Mapping(target = "statusLabel", source = "membershipStatus.label")
    PersonMembershipInfoDto toMembershipInfoDto(Person entity);

    @Mapping(target = ".", source = "membershipInfo")
    @Mapping(target = "statusLabel", source = "membershipStatus.label")
    PersonListMembershipInfoDto toListMembershipInfoDto(Person entity);

    default List<PersonDto> toDtoList(List<Person> people) {
        if (people == null) {
            return null;
        }
        return people.stream()
                .sorted(ROSTER_ORDER)
                .map(this::toDto)
                .toList();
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
}
