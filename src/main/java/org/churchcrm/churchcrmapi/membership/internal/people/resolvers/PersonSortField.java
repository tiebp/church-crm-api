package org.churchcrm.churchcrmapi.membership.internal.people.resolvers;

/**
 * Supported person sort fields and their entity paths.
 */
enum PersonSortField {

    LAST_NAME("name.lastName"),
    FIRST_NAME("name.firstName");

    private final String property;

    PersonSortField(String property) {
        this.property = property;
    }

    String property() {
        return property;
    }
}
