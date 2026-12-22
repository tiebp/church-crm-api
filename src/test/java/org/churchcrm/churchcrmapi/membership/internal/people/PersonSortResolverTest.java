package org.churchcrm.churchcrmapi.membership.internal.people;

import org.churchcrm.churchcrmapi.crosscutting.web.InvalidSortException;
import org.churchcrm.churchcrmapi.crosscutting.web.PageableSortResolver;
import org.churchcrm.churchcrmapi.membership.internal.people.resolvers.PersonSortResolver;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersonSortResolverTest {

    private final PersonSortResolver resolver = new PersonSortResolver();

    @Test
    void defaultsToOldestUpdatedFirstWithoutRequestedSort() {
        Pageable resolved = PageableSortResolver.resolve(PageRequest.of(2, 15), resolver);

        assertThat(resolved.getPageNumber()).isEqualTo(2);
        assertThat(resolved.getPageSize()).isEqualTo(15);
        assertThat(resolved.getSort()).isEqualTo(
                Sort.by(Sort.Order.asc("audit.updatedAt")));
    }

    @Test
    void mapsNameSortAndAppendsOldestUpdatedFirst() {
        Pageable resolved = PageableSortResolver.resolve(
                PageRequest.of(0, 20, Sort.by("name").descending()), resolver);

        assertThat(resolved.getSort()).isEqualTo(Sort.by(
                Sort.Order.desc("name.lastName"),
                Sort.Order.desc("name.firstName"),
                Sort.Order.asc("audit.updatedAt")));
    }

    @Test
    void rejectsDisallowedSortField() {
        assertThatThrownBy(() -> PageableSortResolver.resolve(
                PageRequest.of(0, 20, Sort.by("churchId")), resolver))
                .isInstanceOf(InvalidSortException.class)
                .satisfies(ex -> assertThat(((InvalidSortException) ex).getAllowedFields())
                        .containsExactly("name"));
    }
}
