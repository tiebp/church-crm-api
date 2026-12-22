package org.churchcrm.churchcrmapi.crosscutting.web;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseTest {

    @Test
    void mapsSpringDataPageMetadata() {
        var page = new PageImpl<>(
                List.of("a", "b"),
                PageRequest.of(1, 2),
                5);

        var response = PageResponse.from(page);

        assertThat(response.content()).containsExactly("a", "b");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(5);
        assertThat(response.totalPages()).isEqualTo(3);
        assertThat(response.first()).isFalse();
        assertThat(response.last()).isFalse();
    }

    @Test
    void reportsSinglePageAsFirstAndLast() {
        var page = new PageImpl<>(
                List.of("a"),
                PageRequest.of(0, 20),
                1);

        var response = PageResponse.from(page);

        assertThat(response.first()).isTrue();
        assertThat(response.last()).isTrue();
    }

    @Test
    void reportsEmptyPageAsFirstAndLast() {
        var page = new PageImpl<String>(
                List.of(),
                PageRequest.of(0, 20),
                0);

        var response = PageResponse.from(page);

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
        assertThat(response.first()).isTrue();
        assertThat(response.last()).isTrue();
    }

    @Test
    void canUseMappedContentWithOriginalPageMetadata() {
        var page = new PageImpl<>(
                List.of(1, 2, 3),
                PageRequest.of(0, 3),
                10);

        var response = PageResponse.of(List.of("one", "two", "three"), page);

        assertThat(response.content()).containsExactly("one", "two", "three");
        assertThat(response.totalElements()).isEqualTo(10);
        assertThat(response.totalPages()).isEqualTo(4);
    }

    @Test
    void copiesContentAndTreatsNullAsEmpty() {
        var content = new java.util.ArrayList<>(List.of("a"));
        var page = new PageImpl<>(List.of("a"), PageRequest.of(0, 20), 1);

        var response = PageResponse.of(content, page);
        content.add("b");

        assertThat(response.content()).containsExactly("a");
        assertThat(PageResponse.of(null, page).content()).isEmpty();
    }
}
