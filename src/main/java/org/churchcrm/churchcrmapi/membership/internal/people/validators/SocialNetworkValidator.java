package org.churchcrm.churchcrmapi.membership.internal.people.validators;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Map;
import java.util.Set;

/**
 * Validator for {@link ValidSocialNetwork}.
 */
public class SocialNetworkValidator implements ConstraintValidator<ValidSocialNetwork, Map<String, String>> {

    public static final Set<String> ALLOWED_CODES = Set.of("facebook", "x", "linkedin", "instagram");
    public static final int MAX_HANDLE_LENGTH = 200;

    @Override
    public boolean isValid(Map<String, String> value, ConstraintValidatorContext context) {
        if (value == null || value.isEmpty()) {
            return true;
        }

        return value.entrySet().stream().allMatch(entry ->
                entry.getKey() != null
                        && ALLOWED_CODES.contains(entry.getKey())
                        && entry.getValue() != null
                        && !entry.getValue().isBlank()
                        && entry.getValue().length() <= MAX_HANDLE_LENGTH);
    }
}
