package org.churchcrm.churchcrmapi.organization;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CongregationValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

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
        var dto = new PostCongregationDto("North Campus", null);

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void completeRequestHasNoViolations() {
        var dto = new PostCongregationDto(
                "North Campus",
                new AddressDto("123 Main Street", "Suite 100", "Springfield", "62701"));

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void nameIsTrimmed() {
        var dto = new PostCongregationDto("  North Campus  ", null);

        assertThat(dto.name()).isEqualTo("North Campus");
    }

    @Test
    void nameLengthIsValidatedAfterTrimming() {
        var valid = new PostCongregationDto("  abc  ", null);
        var tooShort = new PostCongregationDto("  ab  ", null);

        assertThat(validator.validate(valid)).isEmpty();
        assertThat(validator.validate(tooShort))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name");
    }

    @Test
    void nameLongerThanTwoHundredCharactersIsRejected() {
        var dto = new PostCongregationDto("a".repeat(201), null);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankNameIsRejected(String name) {
        var dto = new PostCongregationDto(name, null);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name");
    }

    @Test
    void nullNameIsRejected() {
        var dto = new PostCongregationDto(null, null);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name");
    }

    @Test
    void optionalAddressFieldsAreNormalizedToNull() {
        var dto = new PostCongregationDto(
                "North Campus",
                new AddressDto("  123 Main Street  ", "   ", "  Springfield ", "  "));

        assertThat(dto.address().line1()).isEqualTo("123 Main Street");
        assertThat(dto.address().line2()).isNull();
        assertThat(dto.address().city()).isEqualTo("Springfield");
        assertThat(dto.address().postalCode()).isNull();
        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void missingLine1IsRejected() {
        var dto = new PostCongregationDto("North Campus", new AddressDto(null, null, "Springfield", null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("address.line1");
    }

    @Test
    void missingCityIsRejected() {
        var dto = new PostCongregationDto("North Campus", new AddressDto("123 Main Street", null, null, null));

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("address.city");
    }

    @ParameterizedTest
    @ValueSource(strings = {"line2", "postalCode"})
    void tooShortOptionalAddressFieldIsRejected(String field) {
        var address = switch (field) {
            case "line2" -> new AddressDto("123 Main Street", "ab", "Springfield", null);
            case "postalCode" -> new AddressDto("123 Main Street", null, "Springfield", "ab");
            default -> throw new IllegalArgumentException(field);
        };
        var dto = new PostCongregationDto("North Campus", address);

        assertThat(validator.validate(dto))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("address." + field);
    }
}
