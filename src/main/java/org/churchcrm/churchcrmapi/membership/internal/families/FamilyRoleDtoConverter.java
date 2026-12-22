package org.churchcrm.churchcrmapi.membership.internal.families;

import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Binds lowercase family role query parameters to the presentation enum.
 */
@Component
class FamilyRoleDtoConverter implements Converter<String, FamilyRoleDto> {

    @Override
    public FamilyRoleDto convert(String source) {
        return FamilyRoleDto.fromFilter(source);
    }
}
