package org.churchcrm.churchcrmapi.crosscutting.web;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ConstraintViolationExceptionResolverTest {

    private final DataIntegrityViolationException violation =
            new DataIntegrityViolationException("violation");

    @Test
    void returnsFirstResolvedException() {
        ConflictException first = new ConflictException("first", "code", "a");
        ConflictException second = new ConflictException("second", "code", "b");
        List<ConstraintViolationResolver<String>> resolvers = List.of(
                (ex, dto) -> Optional.empty(),
                (ex, dto) -> Optional.of(first),
                (ex, dto) -> Optional.of(second));

        Optional<RuntimeException> result =
                ConstraintViolationExceptionResolver.resolve(violation, "dto", resolvers);

        assertThat(result).contains(first);
    }

    @Test
    void returnsEmptyWhenNoResolverMatches() {
        List<ConstraintViolationResolver<String>> resolvers = List.of(
                (ex, dto) -> Optional.empty(),
                (ex, dto) -> Optional.empty());

        assertThat(ConstraintViolationExceptionResolver.resolve(violation, "dto", resolvers))
                .isEmpty();
    }

    @Test
    void returnsEmptyWhenThereAreNoResolvers() {
        assertThat(ConstraintViolationExceptionResolver.resolve(violation, "dto", List.of()))
                .isEmpty();
    }
}
