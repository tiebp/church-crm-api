package org.churchcrm.churchcrmapi.membership;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Presentation family role codes.
 * The wire format is the lowercase code, not the enum constant name.
 */
@Schema(description = "Family role", allowableValues = {"husband", "wife", "child", "other"})
public enum FamilyRoleDto {

    HUSBAND("husband"),
    WIFE("wife"),
    CHILD("child"),
    OTHER("other");

    private final String code;

    FamilyRoleDto(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }

    @JsonCreator
    public static FamilyRoleDto fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (FamilyRoleDto role : values()) {
            if (role.code.equals(code)) {
                return role;
            }
        }
        throw invalid();
    }

    public static FamilyRoleDto fromFilter(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : fromCode(normalized);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException(
                "Family role must be one of husband, wife, child, other");
    }
}
