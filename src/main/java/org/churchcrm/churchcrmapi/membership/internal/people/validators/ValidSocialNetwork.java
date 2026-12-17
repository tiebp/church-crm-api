package org.churchcrm.churchcrmapi.membership.internal.people.validators;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Validates that social network entries use an allowed code and a non-blank handle
 * of at most 200 characters.
 */
@Documented
@Constraint(validatedBy = SocialNetworkValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER,
        ElementType.ANNOTATION_TYPE, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidSocialNetwork {

    String message() default "Social networks must use one of facebook, x, linkedin, instagram " +
            "and handles must be between 1 and 200 characters";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
