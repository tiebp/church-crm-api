package org.churchcrm.churchcrmapi.membership.internal.families;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class FamilySpecification {
    public static Specification<Family> byChurchId(UUID churchId) {
        return (root, query, criteriaBuilder) -> {
            if (churchId == null) {
                return null;
            }

            return criteriaBuilder.equal(root.get(Family_.CHURCH_ID), churchId);
        };
    }

    public static Specification<Family> byName(String name) {
        return (root, query, criteriaBuilder) -> {
            if (name == null || name.trim().isEmpty()) {
                return criteriaBuilder.conjunction();
            }

            String pattern = "%" + name.trim().toLowerCase(Locale.ROOT) + "%";
            return criteriaBuilder.like(criteriaBuilder.lower(root.get(Family_.NAME)), pattern);
        };
    }
}
