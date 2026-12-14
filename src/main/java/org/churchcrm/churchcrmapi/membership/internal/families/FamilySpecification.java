package org.churchcrm.churchcrmapi.membership.internal.families;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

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

    public static Specification<Family> byName(String name){
        return (root, query, criteriaBuilder) -> {
            if(name == null || name.isEmpty()){
                return null;
            }

            return criteriaBuilder.like(root.get(Family_.NAME), name);
        };
    }
}
