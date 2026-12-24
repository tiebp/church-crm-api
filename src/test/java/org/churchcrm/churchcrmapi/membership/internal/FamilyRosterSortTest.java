package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyRosterSort;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

class FamilyRosterSortTest {

    @Test
    void orderUsesFixedRoleSortOrderThenLastNameFirstNameAndId() {
        assertThat(FamilyRosterSort.ORDER).isEqualTo(Sort.by(
                Sort.Order.asc("familyRoleConfig.sortOrder"),
                Sort.Order.asc("name.lastName"),
                Sort.Order.asc("name.firstName"),
                Sort.Order.asc("id")
        ));
    }

    @Test
    void familyOrderUsesPeoplePrefixForFamilyEntityGraphQuery() {
        assertThat(FamilyRosterSort.FAMILY_ORDER).isEqualTo(Sort.by(
                Sort.Order.asc("people.familyRoleConfig.sortOrder"),
                Sort.Order.asc("people.name.lastName"),
                Sort.Order.asc("people.name.firstName"),
                Sort.Order.asc("people.id")
        ));
    }

    @Test
    void orderIsAscendingOnly() {
        assertThat(FamilyRosterSort.ORDER.stream())
                .allMatch(Sort.Order::isAscending)
                .extracting(Sort.Order::getProperty)
                .containsExactly(
                        "familyRoleConfig.sortOrder",
                        "name.lastName",
                        "name.firstName",
                        "id");
    }
}
