package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.membership.CreatePersonDto;
import org.churchcrm.churchcrmapi.membership.PersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.PersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonNameDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for Person.
 */
@Mapper(componentModel = "spring")
interface PersonMapper {

    /**
     * Converts create DTO to entity.
     * Ignores server-controlled fields (id, audit, churchId, familyId).
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "audit", ignore = true)
    @Mapping(target = "churchId", ignore = true)
    @Mapping(target = "familyId", ignore = true)
    Person toEntity(CreatePersonDto dto);

    PersonName toName(PersonNameDto dto);

    @Mapping(target = "socialNetworks", source = "socialNetwork")
    PersonContactInfo toContactInfo(PersonContactInfoDto dto);

    PersonMembershipInfo toMembershipInfo(PersonMembershipInfoDto dto);

    PersonNameDto toNameDto(PersonName name);

    @Mapping(target = "socialNetwork", source = "socialNetworks")
    PersonContactInfoDto toContactInfoDto(PersonContactInfo contactInfo);

    PersonMembershipInfoDto toMembershipInfoDto(PersonMembershipInfo membershipInfo);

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
                entity.getFamilyRole(),
                entity.getDateOfBirth(),
                contactInfo,
                membershipInfo,
                audit == null ? null : audit.getCreatedBy(),
                audit == null ? null : audit.getCreatedAt(),
                audit == null ? null : audit.getUpdatedBy(),
                audit == null ? null : audit.getUpdatedAt());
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
