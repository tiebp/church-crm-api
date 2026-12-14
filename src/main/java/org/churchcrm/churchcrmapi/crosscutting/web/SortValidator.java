package org.churchcrm.churchcrmapi.crosscutting.web;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class SortValidator {

    private SortValidator() {
    }

    public static void ensureValidSort(Pageable pageable, Set<String> allowedFields) {
        if (pageable == null || pageable.getSort().isUnsorted()) {
            return;
        }

        for (Sort.Order order : pageable.getSort()) {
            String property = order.getProperty();
            if (!allowedFields.contains(property)) {
                throw new InvalidSortException(
                        "Sort field not allowed: '" + property + "'", allowedFields
                );
            }
        }
    }
}