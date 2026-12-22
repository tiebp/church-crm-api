package org.churchcrm.churchcrmapi.crosscutting.web;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConflictSafeSaveTest {

    private final DataIntegrityViolationException violation =
            new DataIntegrityViolationException("violation");

    @Test
    void returnsSavedValueWhenSaveSucceeds() {
        String saved = ConflictSafeSave.saveAndFlush(
                () -> "saved",
                "dto",
                List.<ConstraintViolationResolver<String>>of(
                        (ex, dto) -> Optional.of(new ConflictException("mapped"))),
                new ConflictException("fallback"));

        assertThat(saved).isEqualTo("saved");
    }

    @Test
    void throwsResolvedExceptionWhenSaveViolatesConstraint() {
        ConflictException mapped = new ConflictException("mapped", "name", "dto");

        assertThatThrownBy(() -> ConflictSafeSave.saveAndFlush(
                () -> {
                    throw violation;
                },
                "dto",
                List.<ConstraintViolationResolver<String>>of(
                        (ex, dto) -> Optional.of(mapped)),
                new ConflictException("fallback")))
                .isSameAs(mapped);
    }

    @Test
    void throwsFallbackWhenNoResolverMatches() {
        ConflictException fallback = new ConflictException("fallback");

        assertThatThrownBy(() -> ConflictSafeSave.saveAndFlush(
                () -> {
                    throw violation;
                },
                "dto",
                List.<ConstraintViolationResolver<String>>of(),
                fallback))
                .isSameAs(fallback);
    }
}
