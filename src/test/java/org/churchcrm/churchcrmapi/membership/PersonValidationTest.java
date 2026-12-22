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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersonValidationTest {

    private static final UUID FAMILY_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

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
        var dto = new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("guest", null, null, null));

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void completeRequestHasNoViolations() {
        assertThat(validator.validate(validPerson())).isEmpty();
    }

    @Test
    void optionalNamesAreTrimmed() {
        var dto = new PostPersonNameDto("  Jane  ", "  Ann  ", "  Doe  ");

        assertThat(dto.firstName()).isEqualTo("Jane");
        assertThat(dto.middleName()).isEqualTo("Ann");
        assertThat(dto.lastName()).isEqualTo("Doe");
    }

    @Test
    void blankOptionalNamesBecomeNull() {
        var dto = new PostPersonNameDto("", "   ", "Doe");

        assertThat(dto.firstName()).isNull();
        assertThat(dto.middleName()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankLastNameIsRejected(String lastName) {
        var dto = personWithName(new PostPersonNameDto(null, null, lastName));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name.lastName");
    }

    @Test
    void missingFamilyIdIsRejected() {
        var dto = new PostPersonDto(
                null,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("guest", null, null, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("familyId");
    }

    @Test
    void nullLastNameIsRejected() {
        var dto = personWithName(new PostPersonNameDto(null, null, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name.lastName");
    }

    @Test
    void nameLengthsAreValidatedAfterTrimming() {
        var valid = new PostPersonNameDto("a".repeat(50), "b".repeat(100), "c".repeat(100));
        var tooLongFirst = personWithName(new PostPersonNameDto("a".repeat(51), null, "Doe"));
        var tooLongMiddle = personWithName(new PostPersonNameDto(null, "b".repeat(101), "Doe"));
        var tooLongLast = personWithName(new PostPersonNameDto(null, null, "c".repeat(101)));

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
    @EnumSource(FamilyRoleDto.class)
    void validFamilyRolesAreAccepted(FamilyRoleDto familyRole) {
        var dto = personWithFamilyRole(familyRole);

        assertThat(validator.validate(dto)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Husband", "WIFE", "wife ", "spouse", ""})
    void invalidFamilyRolesAreRejectedDuringDeserialization(String familyRole) {
        assertThatThrownBy(() -> objectMapper.readValue("""
                {"name":{"lastName":"Doe"},"familyRole":"%s",
                 "membershipInfo":{"statusCode":"guest"}}
                """.formatted(familyRole), PostPersonDto.class))
                .isInstanceOf(JsonProcessingException.class);
    }

    @Test
    void omittedDatesAreAccepted() {
        var dto = new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("guest", null, null, null));

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void futureDateOfBirthIsRejected() {
        var dto = new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                LocalDate.now().plusDays(1),
                null,
                new PostPersonMembershipInfoDto("guest", null, null, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("dateOfBirth");
    }

    @ParameterizedTest
    @ValueSource(strings = {"baptismDate", "membershipDate", "friendDate"})
    void futureMembershipDatesAreRejected(String field) {
        var future = LocalDate.now().plusDays(1);
        var info = switch (field) {
            case "baptismDate" -> new PostPersonMembershipInfoDto("guest", future, null, null);
            case "membershipDate" -> new PostPersonMembershipInfoDto("guest", null, future, null);
            case "friendDate" -> new PostPersonMembershipInfoDto("guest", null, null, future);
            default -> throw new IllegalArgumentException(field);
        };
        var dto = new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto(null, null, "Doe"), FamilyRoleDto.OTHER, null, null, info);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("membershipInfo." + field);
    }

    @Test
    void malformedDateOfBirthIsRejected() {
        assertThatThrownBy(() -> objectMapper.readValue("""
                {"name":{"lastName":"Doe"},"familyRole":"other",
                 "dateOfBirth":"12/04/1985","membershipInfo":{"statusCode":"guest"}}
                """, PostPersonDto.class))
                .isInstanceOf(JsonProcessingException.class);
    }

    @Test
    void malformedMembershipDateIsRejected() {
        assertThatThrownBy(() -> objectMapper.readValue("""
                {"name":{"lastName":"Doe"},"familyRole":"other",
                 "membershipInfo":{"statusCode":"guest","baptismDate":"01/01/2000"}}
                """, PostPersonDto.class))
                .isInstanceOf(JsonProcessingException.class);
    }

    @Test
    void omittedContactInfoIsAccepted() {
        var dto = new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("guest", null, null, null));

        assertThat(dto.contactInfo()).isNull();
        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void blankContactFieldsBecomeNull() {
        var contact = new PostPersonContactInfoDto("", "   ", null, "  ", null);

        assertThat(contact.cellPhone()).isNull();
        assertThat(contact.homePhone()).isNull();
        assertThat(contact.email()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"cellPhone", "homePhone", "workPhone"})
    void invalidPhoneLengthIsRejected(String field) {
        var contact = switch (field) {
            case "cellPhone" -> new PostPersonContactInfoDto("12", null, null, null, null);
            case "homePhone" -> new PostPersonContactInfoDto(null, "1".repeat(21), null, null, null);
            case "workPhone" -> new PostPersonContactInfoDto(null, null, "1".repeat(21), null, null);
            default -> throw new IllegalArgumentException(field);
        };
        var dto = personWithContact(contact);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo." + field);
    }

    @Test
    void invalidEmailIsRejected() {
        var dto = personWithContact(new PostPersonContactInfoDto(null, null, null, "not-an-email", null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.email");
    }

    @Test
    void emailLongerThanTwoHundredFiftyFourCharactersIsRejected() {
        var email = "a".repeat(245) + "@example.com";
        var dto = personWithContact(new PostPersonContactInfoDto(null, null, null, email, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.email");
    }

    @Test
    void omittedSocialNetworksAreAccepted() {
        var dto = personWithContact(new PostPersonContactInfoDto(null, null, null, null, null));

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void emptySocialNetworksAreAccepted() {
        var contact = new PostPersonContactInfoDto(null, null, null, null, Map.of());

        assertThat(contact.socialNetwork()).isNull();
        assertThat(validator.validate(personWithContact(contact))).isEmpty();
    }

    @Test
    void unknownSocialNetworkCodeIsRejected() {
        var dto = personWithContact(new PostPersonContactInfoDto(
                null, null, null, null, Map.of("myspace", "jane.doe")));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.socialNetwork");
    }

    @Test
    void blankSocialNetworkHandleIsRejected() {
        var dto = personWithContact(new PostPersonContactInfoDto(
                null, null, null, null, Map.of("facebook", "   ")));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.socialNetwork");
    }

    @Test
    void socialNetworkHandleLongerThanTwoHundredCharactersIsRejected() {
        var dto = personWithContact(new PostPersonContactInfoDto(
                null, null, null, null, Map.of("facebook", "a".repeat(201))));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("contactInfo.socialNetwork");
    }

    @Test
    void validSocialNetworksAreAcceptedAndTrimmed() {
        var contact = new PostPersonContactInfoDto(
                null, null, null, null,
                Map.of("facebook", "  jane.doe  ", "instagram", "janedoe"));
        var dto = personWithContact(contact);

        assertThat(validator.validate(dto)).isEmpty();
        assertThat(contact.socialNetwork())
                .containsEntry("facebook", "jane.doe")
                .containsEntry("instagram", "janedoe");
    }

    private PostPersonDto validPerson() {
        return new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto("Jane", "Ann", "Doe"),
                FamilyRoleDto.WIFE,
                LocalDate.of(1985, 4, 12),
                new PostPersonContactInfoDto(
                        "+1 555 0100", null, null, "jane.doe@example.com",
                        Map.of("facebook", "jane.doe")),
                new PostPersonMembershipInfoDto(
                        "member",
                        LocalDate.of(2000, 1, 1),
                        LocalDate.of(2010, 6, 20),
                        LocalDate.of(2019, 1, 1)));
    }

    private PostPersonDto personWithName(PostPersonNameDto name) {
        return new PostPersonDto(FAMILY_ID,
                name, FamilyRoleDto.OTHER, null, null,
                new PostPersonMembershipInfoDto("guest", null, null, null));
    }

    private PostPersonDto personWithFamilyRole(FamilyRoleDto familyRole) {
        return new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto(null, null, "Doe"), familyRole, null, null,
                new PostPersonMembershipInfoDto("guest", null, null, null));
    }

    private PostPersonDto personWithContact(PostPersonContactInfoDto contact) {
        return new PostPersonDto(FAMILY_ID,
                new PostPersonNameDto(null, null, "Doe"), FamilyRoleDto.OTHER, null, contact,
                new PostPersonMembershipInfoDto("guest", null, null, null));
    }
}
