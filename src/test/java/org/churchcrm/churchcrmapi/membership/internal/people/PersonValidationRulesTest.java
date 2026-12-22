package org.churchcrm.churchcrmapi.membership.internal.people;

import org.churchcrm.churchcrmapi.crosscutting.web.ValidationRule;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.PostPersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.PostPersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonNameDto;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.BaptismDateInFutureException;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.DateOfBirthInFutureException;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.FriendDateInFutureException;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.InvalidSocialNetworkException;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.MembershipDateInFutureException;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.MissingFamilyIdException;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.BaptismDateNotInFutureRule;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.DateOfBirthNotInFutureRule;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.FriendDateNotInFutureRule;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.MembershipDateNotInFutureRule;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.MissingFamilyIdRule;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.SocialNetworkRule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PersonValidationRulesTest {

    private static final UUID FAMILY_ID = UUID.randomUUID();

    @Test
    void missingFamilyIdRuleRejectsNullAndAcceptsPresentFamilyId() {
        ValidationRule<PostPersonDto> rule = new MissingFamilyIdRule();

        assertThat(failure(rule, person(null, null, null, null)))
                .isInstanceOf(MissingFamilyIdException.class);
        assertThat(rule.validate(person(FAMILY_ID, null, null, null))).isEmpty();
    }

    @Test
    void dateOfBirthRuleRejectsFutureAndAcceptsTodayOrOmitted() {
        ValidationRule<PostPersonDto> rule = new DateOfBirthNotInFutureRule();
        LocalDate today = LocalDate.now();

        assertThat(failure(rule, person(FAMILY_ID, today.plusDays(1), null, null)))
                .isInstanceOf(DateOfBirthInFutureException.class);
        assertThat(rule.validate(person(FAMILY_ID, today, null, null))).isEmpty();
        assertThat(rule.validate(person(FAMILY_ID, null, null, null))).isEmpty();
    }

    @Test
    void membershipDateRulesRejectFutureAndAcceptTodayOrOmitted() {
        LocalDate today = LocalDate.now();
        LocalDate future = today.plusDays(1);

        assertThat(failure(new BaptismDateNotInFutureRule(),
                person(FAMILY_ID, null,
                        new PostPersonMembershipInfoDto("member", future, null, null), null)))
                .isInstanceOf(BaptismDateInFutureException.class);
        assertThat(failure(new MembershipDateNotInFutureRule(),
                person(FAMILY_ID, null,
                        new PostPersonMembershipInfoDto("member", null, future, null), null)))
                .isInstanceOf(MembershipDateInFutureException.class);
        assertThat(failure(new FriendDateNotInFutureRule(),
                person(FAMILY_ID, null,
                        new PostPersonMembershipInfoDto("member", null, null, future), null)))
                .isInstanceOf(FriendDateInFutureException.class);

        PostPersonMembershipInfoDto todayInfo =
                new PostPersonMembershipInfoDto("member", today, today, today);
        assertThat(new BaptismDateNotInFutureRule().validate(person(FAMILY_ID, null, todayInfo, null))).isEmpty();
        assertThat(new MembershipDateNotInFutureRule().validate(person(FAMILY_ID, null, todayInfo, null))).isEmpty();
        assertThat(new FriendDateNotInFutureRule().validate(person(FAMILY_ID, null, todayInfo, null))).isEmpty();
        assertThat(new BaptismDateNotInFutureRule().validate(person(FAMILY_ID, null, null, null))).isEmpty();
    }

    @Test
    void socialNetworkRuleRejectsInvalidEntriesAndAcceptsValidOrOmitted() {
        ValidationRule<PostPersonDto> rule = new SocialNetworkRule();
        PostPersonContactInfoDto valid = new PostPersonContactInfoDto(
                null, null, null, null, Map.of("facebook", "jane.doe"));

        assertThat(failure(rule, person(FAMILY_ID, null, null, new PostPersonContactInfoDto(
                null, null, null, null, Map.of("myspace", "jane.doe")))))
                .isInstanceOf(InvalidSocialNetworkException.class);
        assertThat(failure(rule, person(FAMILY_ID, null, null, new PostPersonContactInfoDto(
                null, null, null, null, Map.of("facebook", "   ")))))
                .isInstanceOf(InvalidSocialNetworkException.class);
        assertThat(failure(rule, person(FAMILY_ID, null, null, new PostPersonContactInfoDto(
                null, null, null, null, Map.of("facebook", "a".repeat(201))))))
                .isInstanceOf(InvalidSocialNetworkException.class);
        assertThat(rule.validate(person(FAMILY_ID, null, null, valid))).isEmpty();
        assertThat(rule.validate(person(FAMILY_ID, null, null, null))).isEmpty();
    }

    private static RuntimeException failure(ValidationRule<PostPersonDto> rule, PostPersonDto dto) {
        return rule.validate(dto).orElseThrow();
    }

    private static PostPersonDto person(
            UUID familyId,
            LocalDate dateOfBirth,
            PostPersonMembershipInfoDto membershipInfo,
            PostPersonContactInfoDto contactInfo) {
        return new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                dateOfBirth,
                contactInfo,
                membershipInfo);
    }
}
