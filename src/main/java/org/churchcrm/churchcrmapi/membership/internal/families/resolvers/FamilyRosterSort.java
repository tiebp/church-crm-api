package org.churchcrm.churchcrmapi.membership.internal.families.resolvers;

import org.springframework.data.domain.Sort;

/**
 * Fixed SQL ordering for the embedded family roster.
 * Roster ordering is not user-selectable.
 */
public final class FamilyRosterSort {

    public static final Sort ORDER = Sort.by(
            Sort.Order.asc("familyRoleConfig.sortOrder"),
            Sort.Order.asc("name.lastName"),
            Sort.Order.asc("name.firstName"),
            Sort.Order.asc("id")
    );

    private FamilyRosterSort() {
    }
}
