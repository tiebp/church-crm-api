package org.churchcrm.churchcrmapi.membership.internal.roles;

import org.churchcrm.churchcrmapi.membership.CreateFamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for FamilyRole.
 */
@Mapper(componentModel = "spring")
public interface FamilyRoleMapper {

    /**
     * Converts entity to DTO, flattening the embedded audit fields.
     */
    @Mapping(target = "createdAt", source = "audit.createdAt")
    @Mapping(target = "createdBy", source = "audit.createdBy")
    @Mapping(target = "updatedAt", source = "audit.updatedAt")
    @Mapping(target = "updatedBy", source = "audit.updatedBy")
    FamilyRoleDto toDto(FamilyRole entity);

    /**
     * Converts create DTO to entity.
     * Ignores server-controlled fields (id, audit, churchId, active).
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "audit", ignore = true)
    @Mapping(target = "churchId", ignore = true)
    @Mapping(target = "active", ignore = true)
    FamilyRole toEntity(CreateFamilyRoleDto dto);
}
