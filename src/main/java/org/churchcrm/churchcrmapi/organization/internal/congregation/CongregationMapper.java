package org.churchcrm.churchcrmapi.organization.internal.congregation;

import org.churchcrm.churchcrmapi.organization.AddressDto;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.CongregationSummaryDto;
import org.churchcrm.churchcrmapi.organization.PostCongregationDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for Congregation.
 */
@Mapper(componentModel = "spring")
public interface CongregationMapper {

    @Mapping(target = "churchId", source = "church.id")
    @Mapping(target = "createdBy", source = "audit.createdBy")
    @Mapping(target = "createdAt", source = "audit.createdAt")
    @Mapping(target = "updatedBy", source = "audit.updatedBy")
    @Mapping(target = "updatedAt", source = "audit.updatedAt")
    CongregationDto toDto(Congregation congregation);

    @Mapping(target = "churchId", source = "church.id")
    CongregationSummaryDto toSummary(Congregation congregation);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "audit", ignore = true)
    @Mapping(target = "church", ignore = true)
    @Mapping(target = "isMain", ignore = true)
    Congregation toEntity(PostCongregationDto dto);

    Address toAddress(AddressDto dto);

    AddressDto toAddressDto(Address address);
}
