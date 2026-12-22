package org.churchcrm.churchcrmapi.membership.internal.people.validators;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRule;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.InvalidSocialNetworkException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
@Order(500)
public class SocialNetworkRule implements ValidationRule<PostPersonDto> {

    @Override
    public Optional<? extends ValidationException> validate(PostPersonDto target) {
        if (target.contactInfo() == null) {
            return Optional.empty();
        }

        Map<String, String> socialNetwork = target.contactInfo().socialNetwork();
        if (socialNetwork == null) {
            return Optional.empty();
        }

        boolean invalid = socialNetwork.entrySet().stream().anyMatch(entry ->
                entry.getKey() == null
                        || !SocialNetworkValidator.ALLOWED_CODES.contains(entry.getKey())
                        || entry.getValue() == null
                        || entry.getValue().isBlank()
                        || entry.getValue().length() > SocialNetworkValidator.MAX_HANDLE_LENGTH);

        if (invalid) {
            return Optional.of(new InvalidSocialNetworkException());
        }
        return Optional.empty();
    }
}
