package org.churchcrm.churchcrmapi.crosscutting.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;
import java.util.function.Function;

/**
 * Resolves API sort requests into validated, entity-aware pageables.
 */
public final class PageableSortResolver {

    private PageableSortResolver() {
    }

    public static Pageable resolve(Pageable pageable, SortResolver resolver) {
        Map<String, Function<Sort.Direction, Sort>> sortFields = resolver.sortFields();
        SortValidator.ensureValidSort(pageable, sortFields.keySet());

        Sort requestedSort = pageable.getSort().stream()
                .map(order -> sortFields.get(order.getProperty()).apply(order.getDirection()))
                .reduce(Sort.unsorted(), Sort::and);

        return PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                SortDefaults.appendOldestUpdatedFirst(requestedSort)
        );
    }
}
