package org.churchcrm.churchcrmapi.membership.internal.families;

import org.churchcrm.churchcrmapi.crosscutting.web.GenericConjunction;
import org.churchcrm.churchcrmapi.membership.FamilyAddressDto;
import org.churchcrm.churchcrmapi.membership.FamilyDto;
import org.churchcrm.churchcrmapi.membership.FamilySearchFilter;
import org.churchcrm.churchcrmapi.membership.FamilySummaryDto;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyAddressDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.UUID;

/**
 * MapStruct mapper for Family.
 */
@Mapper(componentModel = "spring")
public interface FamilyMapper {

    /**
     * Converts entity to the family read model with its roster,
     * flattening the embedded audit fields.
     */
    @Mapping(target = "createdAt", source = "entity.audit.createdAt")
    @Mapping(target = "createdBy", source = "entity.audit.createdBy")
    @Mapping(target = "updatedAt", source = "entity.audit.updatedAt")
    @Mapping(target = "updatedBy", source = "entity.audit.updatedBy")
    @Mapping(target = "people", source = "people")
    FamilyDto toDto(Family entity, List<PersonDto> people);

    /**
     * Converts entity to the family list read model.
     * The roster and audit fields are intentionally omitted.
     */
    FamilySummaryDto toSummary(Family entity);

    /**
     * Converts the create request to an entity.
     * Ignores server-controlled fields (id, audit, churchId).
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "audit", ignore = true)
    @Mapping(target = "churchId", ignore = true)
    @Mapping(target = "people", ignore = true)
    Family toEntity(PostFamilyDto dto);

    FamilyAddress toAddress(PostFamilyAddressDto dto);

    default Specification<Family> toSpecification(FamilySearchFilter filter, UUID churchId) {
        Specification<Family> spec = GenericConjunction.conjunction();

        return Specification
                .where(spec)
                .and(FamilySpecification.byChurchId(churchId))
                .and(FamilySpecification.byName(filter.name()));

    }

    default FamilyAddressDto toAddressDto(FamilyAddress address) {
        if (address == null || isEmpty(address)) {
            return null;
        }
        return new FamilyAddressDto(
                address.getLine1(),
                address.getLine2(),
                address.getCity(),
                address.getState(),
                address.getCountry(),
                address.getPostalCode()
        );
    }

    private boolean isEmpty(FamilyAddress address) {
        return address.getLine1() == null
                && address.getLine2() == null
                && address.getCity() == null
                && address.getState() == null
                && address.getCountry() == null
                && address.getPostalCode() == null;
    }
}
