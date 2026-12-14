package org.churchcrm.churchcrmapi.membership.internal.people;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persists family roles as their lowercase codes.
 */
@Converter
class FamilyRoleAttributeConverter implements AttributeConverter<FamilyRole, String> {

    @Override
    public String convertToDatabaseColumn(FamilyRole role) {
        return role == null ? null : role.code();
    }

    @Override
    public FamilyRole convertToEntityAttribute(String code) {
        return FamilyRole.fromCode(code);
    }
}
