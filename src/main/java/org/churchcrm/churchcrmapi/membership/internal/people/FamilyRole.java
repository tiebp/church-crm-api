package org.churchcrm.churchcrmapi.membership.internal.people;

/**
 * Domain family roles. The code is the persisted value.
 */
public enum FamilyRole {

    HUSBAND("husband", 0),
    WIFE("wife", 1),
    CHILD("child", 2),
    OTHER("other", 3);

    private final String code;
    private final int sortOrder;

    FamilyRole(String code, int sortOrder) {
        this.code = code;
        this.sortOrder = sortOrder;
    }

    String code() {
        return code;
    }

    public int sortOrder() {
        return sortOrder;
    }

    public static FamilyRole fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (FamilyRole role : values()) {
            if (role.code.equals(code)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown family role code: " + code);
    }
}
