package org.churchcrm.churchcrmapi.membership.internal.people.resolvers;

import org.churchcrm.churchcrmapi.crosscutting.web.SortResolver;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Function;

/**
 * Defines supported person search sort fields.
 */
@Component
public class PersonSortResolver implements SortResolver {

    private static final Map<String, Function<Sort.Direction, Sort>> SORT_FIELDS = Map.of(
            "name", direction -> Sort.by(
                    new Sort.Order(direction, PersonSortField.LAST_NAME.property()),
                    new Sort.Order(direction, PersonSortField.FIRST_NAME.property())
            )
    );

    @Override
    public Map<String, Function<Sort.Direction, Sort>> sortFields() {
        return SORT_FIELDS;
    }
}
