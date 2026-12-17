package org.churchcrm.churchcrmapi.membership.internal.families;

import org.churchcrm.churchcrmapi.crosscutting.web.GenericConjunction;
import org.churchcrm.churchcrmapi.membership.FamilyAddressDto;
import org.churchcrm.churchcrmapi.membership.FamilyDto;
import org.churchcrm.churchcrmapi.membership.FamilySearchFilter;
import org.churchcrm.churchcrmapi.membership.FamilySummaryDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyAddressDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonMapper;
import org.mapstruct.Condition;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

/**
 * MapStruct mapper for Family.
 */
@Mapper(
        componentModel = "spring",
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        uses = PersonMapper.class)
public interface FamilyMapper {

    /**
     * Converts entity to the family read model with its ordered roster,
     * flattening the embedded audit fields.
     */
    @Mapping(target = "createdAt", source = "audit.createdAt")
    @Mapping(target = "createdBy", source = "audit.createdBy")
    @Mapping(target = "updatedAt", source = "audit.updatedAt")
    @Mapping(target = "updatedBy", source = "audit.updatedBy")
    FamilyDto toDto(Family entity);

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

    @Condition
    default boolean isNotEmpty(FamilyAddress address) {
        return address != null && !isEmpty(address);
    }

    FamilyAddressDto toAddressDto(FamilyAddress address);

    private boolean isEmpty(FamilyAddress address) {
        return address.getLine1() == null
                && address.getLine2() == null
                && address.getCity() == null
                && address.getState() == null
                && address.getCountry() == null
                && address.getPostalCode() == null;
    }

    default Specification<Family> toSpecification(FamilySearchFilter filter, UUID churchId) {
        Specification<Family> spec = GenericConjunction.conjunction();

        return Specification
                .where(spec)
                .and(FamilySpecification.byChurchId(churchId))
                .and(FamilySpecification.byName(filter.name()));
    }
}
