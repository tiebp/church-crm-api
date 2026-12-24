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

    public static final Sort FAMILY_ORDER = Sort.by(
            Sort.Order.asc("people.familyRoleConfig.sortOrder"),
            Sort.Order.asc("people.name.lastName"),
            Sort.Order.asc("people.name.firstName"),
            Sort.Order.asc("people.id")
    );

    private FamilyRosterSort() {
    }
}
