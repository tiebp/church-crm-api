package org.churchcrm.churchcrmapi.membership;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersonValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    void minimalRequestHasNoViolations() {
        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("guest", null, null, null));

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void completeRequestHasNoViolations() {
        assertThat(validator.validate(validPerson())).isEmpty();
    }

    @Test
    void optionalNamesAreTrimmed() {
        var dto = new PersonNameDto("  Jane  ", "  Ann  ", "  Doe  ");

        assertThat(dto.firstName()).isEqualTo("Jane");
        assertThat(dto.middleName()).isEqualTo("Ann");
        assertThat(dto.lastName()).isEqualTo("Doe");
    }

    @Test
    void blankOptionalNamesBecomeNull() {
        var dto = new PersonNameDto("", "   ", "Doe");

        assertThat(dto.firstName()).isNull();
        assertThat(dto.middleName()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankLastNameIsRejected(String lastName) {
        var dto = personWithName(new PersonNameDto(null, null, lastName));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name.lastName");
    }

    @Test
    void nullLastNameIsRejected() {
        var dto = personWithName(new PersonNameDto(null, null, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name.lastName");
    }

    @Test
    void nameLengthsAreValidatedAfterTrimming() {
        var valid = new PersonNameDto("a".repeat(50), "b".repeat(100), "c".repeat(100));
        var tooLongFirst = personWithName(new PersonNameDto("a".repeat(51), null, "Doe"));
        var tooLongMiddle = personWithName(new PersonNameDto(null, "b".repeat(101), "Doe"));
        var tooLongLast = personWithName(new PersonNameDto(null, null, "c".repeat(101)));

        assertThat(validator.validate(valid)).isEmpty();
        assertThat(validator.validate(tooLongFirst))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name.firstName");
        assertThat(validator.validate(tooLongMiddle))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name.middleName");
        assertThat(validator.validate(tooLongLast))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name.lastName");
    }

    @ParameterizedTest
    @ValueSource(strings = {"husband", "wife", "child", "other"})
    void validFamilyRolesAreAccepted(String familyRole) {
        var dto = personWithFamilyRole(familyRole);

        assertThat(validator.validate(dto)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Husband", "WIFE", "wife ", "spouse", ""})
    void invalidFamilyRolesAreRejected(String familyRole) {
        var dto = personWithFamilyRole(familyRole);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("familyRole");
    }

    @Test
    void omittedDatesAreAccepted() {
        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("guest", null, null, null));

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void futureDateOfBirthIsRejected() {
        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                LocalDate.now().plusDays(1),
                null,
                new PersonMembershipInfoDto("guest", null, null, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("dateOfBirth");
    }

    @ParameterizedTest
    @ValueSource(strings = {"baptismDate", "membershipDate", "friendDate"})
    void futureMembershipDatesAreRejected(String field) {
        var future = LocalDate.now().plusDays(1);
        var info = switch (field) {
            case "baptismDate" -> new PersonMembershipInfoDto("guest", future, null, null);
            case "membershipDate" -> new PersonMembershipInfoDto("guest", null, future, null);
            case "friendDate" -> new PersonMembershipInfoDto("guest", null, null, future);
            default -> throw new IllegalArgumentException(field);
        };
        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"), "other", null, null, info);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("membershipInfo." + field);
    }

    @Test
    void malformedDateOfBirthIsRejected() {
        assertThatThrownBy(() -> objectMapper.readValue("""
                {"name":{"lastName":"Doe"},"familyRole":"other",
                 "dateOfBirth":"12/04/1985","membershipInfo":{"statusCode":"guest"}}
                """, CreatePersonDto.class))
                .isInstanceOf(JsonProcessingException.class);
    }

    @Test
    void malformedMembershipDateIsRejected() {
        assertThatThrownBy(() -> objectMapper.readValue("""
                {"name":{"lastName":"Doe"},"familyRole":"other",
                 "membershipInfo":{"statusCode":"guest","baptismDate":"01/01/2000"}}
                """, CreatePersonDto.class))
                .isInstanceOf(JsonProcessingException.class);
    }

    @Test
    void omittedContactInfoIsAccepted() {
        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("guest", null, null, null));

        assertThat(dto.contactInfo()).isNull();
        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void blankContactFieldsBecomeNull() {
        var contact = new PersonContactInfoDto("", "   ", null, "  ", null);

        assertThat(contact.cellPhone()).isNull();
        assertThat(contact.homePhone()).isNull();
        assertThat(contact.email()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"cellPhone", "homePhone", "workPhone"})
    void invalidPhoneLengthIsRejected(String field) {
        var contact = switch (field) {
            case "cellPhone" -> new PersonContactInfoDto("12", null, null, null, null);
            case "homePhone" -> new PersonContactInfoDto(null, "1".repeat(21), null, null, null);
            case "workPhone" -> new PersonContactInfoDto(null, null, "1".repeat(21), null, null);
            default -> throw new IllegalArgumentException(field);
        };
        var dto = personWithContact(contact);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo." + field);
    }

    @Test
    void invalidEmailIsRejected() {
        var dto = personWithContact(new PersonContactInfoDto(null, null, null, "not-an-email", null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.email");
    }

    @Test
    void emailLongerThanTwoHundredFiftyFourCharactersIsRejected() {
        var email = "a".repeat(245) + "@example.com";
        var dto = personWithContact(new PersonContactInfoDto(null, null, null, email, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.email");
    }

    @Test
    void omittedSocialNetworksAreAccepted() {
        var dto = personWithContact(new PersonContactInfoDto(null, null, null, null, null));

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void emptySocialNetworksAreAccepted() {
        var contact = new PersonContactInfoDto(null, null, null, null, Map.of());

        assertThat(contact.socialNetwork()).isNull();
        assertThat(validator.validate(personWithContact(contact))).isEmpty();
    }

    @Test
    void unknownSocialNetworkCodeIsRejected() {
        var dto = personWithContact(new PersonContactInfoDto(
                null, null, null, null, Map.of("myspace", "jane.doe")));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.socialNetwork");
    }

    @Test
    void blankSocialNetworkHandleIsRejected() {
        var dto = personWithContact(new PersonContactInfoDto(
                null, null, null, null, Map.of("facebook", "   ")));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.socialNetwork");
    }

    @Test
    void socialNetworkHandleLongerThanTwoHundredCharactersIsRejected() {
        var dto = personWithContact(new PersonContactInfoDto(
                null, null, null, null, Map.of("facebook", "a".repeat(201))));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.socialNetwork");
    }

    @Test
    void validSocialNetworksAreAcceptedAndTrimmed() {
        var contact = new PersonContactInfoDto(
                null, null, null, null,
                Map.of("facebook", "  jane.doe  ", "instagram", "janedoe"));
        var dto = personWithContact(contact);

        assertThat(validator.validate(dto)).isEmpty();
        assertThat(contact.socialNetwork())
                .containsEntry("facebook", "jane.doe")
                .containsEntry("instagram", "janedoe");
    }

    private CreatePersonDto validPerson() {
        return new CreatePersonDto(
                new PersonNameDto("Jane", "Ann", "Doe"),
                "wife",
                LocalDate.of(1985, 4, 12),
                new PersonContactInfoDto(
                        "+1 555 0100", null, null, "jane.doe@example.com",
                        Map.of("facebook", "jane.doe")),
                new PersonMembershipInfoDto(
                        "member",
                        LocalDate.of(2000, 1, 1),
                        LocalDate.of(2010, 6, 20),
                        LocalDate.of(2019, 1, 1)));
    }

    private CreatePersonDto personWithName(PersonNameDto name) {
        return new CreatePersonDto(
                name, "other", null, null,
                new PersonMembershipInfoDto("guest", null, null, null));
    }

    private CreatePersonDto personWithFamilyRole(String familyRole) {
        return new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"), familyRole, null, null,
                new PersonMembershipInfoDto("guest", null, null, null));
    }

    private CreatePersonDto personWithContact(PersonContactInfoDto contact) {
        return new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"), "other", null, contact,
                new PersonMembershipInfoDto("guest", null, null, null));
    }
}
