package org.churchcrm.churchcrmapi.crosscutting.web;

import org.springframework.data.domain.Sort;

/**
 * Shared default ordering helpers for paged search endpoints.
 */
public final class SortDefaults {

    public static final String UPDATED_AT_PROPERTY = "audit.updatedAt";

    private SortDefaults() {
    }

    public static Sort oldestUpdatedFirst() {
        return Sort.by(Sort.Order.asc(UPDATED_AT_PROPERTY));
    }

    public static Sort appendOldestUpdatedFirst(Sort requestedSort) {
        if (requestedSort == null || requestedSort.isUnsorted()) {
            return oldestUpdatedFirst();
        }

        return requestedSort.and(oldestUpdatedFirst());
    }
}
