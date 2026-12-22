package org.churchcrm.churchcrmapi.crosscutting.web;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidationRuleResolverTest {

    @Test
    void bothMethodsDoNothingWhenAllRulesPass() {
        ValidationRule<String> first = target -> Optional.empty();
        ValidationRule<String> second = target -> Optional.empty();
        List<ValidationRule<String>> rules = List.of(first, second);

        assertThatCode(() -> ValidationRuleResolver.validateFailFast("target", rules))
                .doesNotThrowAnyException();
        assertThatCode(() -> ValidationRuleResolver.validateAggregated("target", rules))
                .doesNotThrowAnyException();
    }

    @Test
    void validateFailFastThrowsFirstExceptionInOrderAndStopsEvaluating() {
        ValidationException first = new ValidationException(
                "invalid", "familyId", "Family is required");
        ValidationException second = new ValidationException(
                "invalid", "dateOfBirth", "Date of birth cannot be in the future");
        AtomicBoolean laterRuleCalled = new AtomicBoolean();

        ValidationRule<String> firstRule = target -> Optional.of(first);
        ValidationRule<String> secondRule = target -> {
            laterRuleCalled.set(true);
            return Optional.of(second);
        };

        assertThatThrownBy(() -> ValidationRuleResolver.validateFailFast(
                "target",
                List.of(firstRule, secondRule)))
                .isSameAs(first);

        assertThat(laterRuleCalled).isFalse();
    }

    @Test
    void validateAggregatedThrowsSingleValidationExceptionUnchangedAfterEvaluatingAllRules() {
        ValidationException failure = new ValidationException(
                "invalid", "familyId", "Family is required");
        AtomicBoolean laterRuleCalled = new AtomicBoolean();

        ValidationRule<String> failing = target -> Optional.of(failure);
        ValidationRule<String> later = target -> {
            laterRuleCalled.set(true);
            return Optional.empty();
        };

        assertThatThrownBy(() -> ValidationRuleResolver.validateAggregated(
                "target",
                List.of(failing, later)))
                .isSameAs(failure);

        assertThat(laterRuleCalled).isTrue();
    }

    @Test
    void validateAggregatedAggregatesValidationExceptionsInRuleOrder() {
        ValidationException first = new ValidationException(
                "invalid", "familyId", "Family is required");
        ValidationException second = new ValidationException(
                "invalid", "dateOfBirth", "Date of birth cannot be in the future");
        AtomicBoolean laterRuleCalled = new AtomicBoolean();

        ValidationRule<String> firstRule = target -> Optional.of(first);
        ValidationRule<String> secondRule = target -> Optional.of(second);
        ValidationRule<String> later = target -> {
            laterRuleCalled.set(true);
            return Optional.empty();
        };

        assertThatThrownBy(() -> ValidationRuleResolver.validateAggregated(
                "target",
                List.of(firstRule, secondRule, later)))
                .isInstanceOf(AggregateValidationException.class)
                .satisfies(exception -> {
                    ValidationException validationException = (ValidationException) exception;

                    assertThat(validationException.getFieldErrors())
                            .containsEntry("familyId", "Family is required")
                            .containsEntry("dateOfBirth", "Date of birth cannot be in the future");
                    assertThat(validationException.getErrors()).containsExactly(
                            new ValidationError("familyId", "Family is required"),
                            new ValidationError("dateOfBirth", "Date of birth cannot be in the future"));
                });

        assertThat(laterRuleCalled).isTrue();
    }

    @Test
    void validateAggregatedPreservesAllErrorsForTheSameFieldWhileKeepingFirstFieldError() {
        ValidationException first = new ValidationException(
                "invalid", "socialNetwork", "Unknown network");
        ValidationException second = new ValidationException(
                "invalid", "socialNetwork", "Handle is too long");

        assertThatThrownBy(() -> ValidationRuleResolver.validateAggregated(
                "target",
                List.of(
                        target -> Optional.of(first),
                        target -> Optional.of(second))))
                .isInstanceOf(AggregateValidationException.class)
                .satisfies(exception -> {
                    ValidationException validationException = (ValidationException) exception;

                    assertThat(validationException.getFieldErrors())
                            .containsEntry("socialNetwork", "Unknown network");
                    assertThat(validationException.getErrors()).containsExactly(
                            new ValidationError("socialNetwork", "Unknown network"),
                            new ValidationError("socialNetwork", "Handle is too long"));
                });
    }

    @Test
    void validateAggregatedPropagatesThrownRuntimeExceptionImmediatelyAndStopsEvaluating() {
        RuntimeException failure = new IllegalStateException("invalid");
        AtomicBoolean laterRuleCalled = new AtomicBoolean();

        ValidationRule<String> passing = target -> Optional.empty();
        ValidationRule<String> failing = target -> {
            throw failure;
        };
        ValidationRule<String> later = target -> {
            laterRuleCalled.set(true);
            return Optional.empty();
        };

        assertThatThrownBy(() -> ValidationRuleResolver.validateAggregated(
                "target",
                List.of(passing, failing, later)))
                .isSameAs(failure);

        assertThat(laterRuleCalled).isFalse();
    }

    @Test
    void validateAggregatedThrowsFieldlessValidationExceptionImmediately() {
        ValidationException fieldless = new ValidationException("invalid request");
        AtomicBoolean laterRuleCalled = new AtomicBoolean();

        ValidationRule<String> failing = target -> Optional.of(fieldless);
        ValidationRule<String> later = target -> {
            laterRuleCalled.set(true);
            return Optional.empty();
        };

        assertThatThrownBy(() -> ValidationRuleResolver.validateAggregated(
                "target",
                List.of(failing, later)))
                .isSameAs(fieldless);

        assertThat(laterRuleCalled).isFalse();
    }

    @Test
    void validateAggregatedPropagatesThrownExceptionAfterEarlierValidationFailures() {
        ValidationException validationFailure = new ValidationException(
                "invalid", "familyId", "Family is required");
        RuntimeException domainFailure = new IllegalStateException("not found");

        assertThatThrownBy(() -> ValidationRuleResolver.validateAggregated(
                "target",
                List.of(
                        target -> Optional.of(validationFailure),
                        target -> {
                            throw domainFailure;
                        })))
                .isSameAs(domainFailure);
    }
}
