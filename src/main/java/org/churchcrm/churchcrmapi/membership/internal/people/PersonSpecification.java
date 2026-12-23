package org.churchcrm.churchcrmapi.membership.internal.people;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PersonSpecification {

    public static Specification<Person> byChurchId(UUID churchId) {
        return (root, query, criteriaBuilder) -> {
            if (churchId == null) {
                return criteriaBuilder.conjunction();
            }

            return criteriaBuilder.equal(root.get(Person_.CHURCH_ID), churchId);
        };
    }

    public static Specification<Person> byName(String name) {
        return (root, query, criteriaBuilder) -> {
            if (name == null || name.trim().isEmpty()) {
                return criteriaBuilder.conjunction();
            }

            String pattern = "%" + name.trim().toLowerCase(Locale.ROOT) + "%";
            return criteriaBuilder.or(
                    criteriaBuilder.like(
                            criteriaBuilder.lower(root.get(Person_.NAME).get(PersonName_.FIRST_NAME)), pattern),
                    criteriaBuilder.like(
                            criteriaBuilder.lower(root.get(Person_.NAME).get(PersonName_.MIDDLE_NAME)), pattern),
                    criteriaBuilder.like(
                            criteriaBuilder.lower(root.get(Person_.NAME).get(PersonName_.LAST_NAME)), pattern));
        };
    }

    public static Specification<Person> byFamilyId(UUID familyId) {
        return (root, query, criteriaBuilder) -> {
            if (familyId == null) {
                return criteriaBuilder.conjunction();
            }

            return criteriaBuilder.equal(root.get(Person_.FAMILY_ID), familyId);
        };
    }

    public static Specification<Person> byFamilyRole(String code) {
        return (root, query, criteriaBuilder) -> {
            if (code == null || code.trim().isEmpty()) {
                return criteriaBuilder.conjunction();
            }

            return criteriaBuilder.equal(root.get(Person_.FAMILY_ROLE), code);
        };
    }

    public static Specification<Person> byStatusCode(String code) {
        return (root, query, criteriaBuilder) -> {
            if (code == null || code.trim().isEmpty()) {
                return criteriaBuilder.conjunction();
            }

            return criteriaBuilder.equal(
                    root.get(Person_.MEMBERSHIP_INFO).get(PersonMembershipInfo_.STATUS_CODE), code);
        };
    }
}
