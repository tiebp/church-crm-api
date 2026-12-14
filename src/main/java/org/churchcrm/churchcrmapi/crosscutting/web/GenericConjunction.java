package org.churchcrm.churchcrmapi.crosscutting.web;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class GenericConjunction {

    public static <T> Specification<T> conjunction(){
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.conjunction();
    }
}
