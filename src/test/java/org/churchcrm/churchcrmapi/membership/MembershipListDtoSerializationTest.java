package org.churchcrm.churchcrmapi.membership;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MembershipListDtoSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void familySummarySerializesOnlyListFields() throws Exception {
        var dto = new FamilySummaryDto(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Doe",
                new FamilyAddressDto("123 Main Street", null, "Springfield", null, null, null),
                LocalDate.of(2005, 6, 18));

        String json = objectMapper.writeValueAsString(dto);

        assertThat(json)
                .contains("\"id\"")
                .contains("\"churchId\"")
                .contains("\"congregationId\"")
                .contains("\"name\"")
                .contains("\"address\"")
                .contains("\"weddingDate\"")
                .doesNotContain("\"people\"")
                .doesNotContain("\"createdBy\"")
                .doesNotContain("\"createdAt\"")
                .doesNotContain("\"updatedBy\"")
                .doesNotContain("\"updatedAt\"");
    }

    @Test
    void personListItemSerializesOnlyListFields() throws Exception {
        var dto = new PersonListItemDto(
                UUID.randomUUID(),
                new PersonNameDto("Jane", "Ann", "Doe"),
                UUID.randomUUID(),
                "Doe Family",
                "wife",
                "Wife",
                LocalDate.of(1985, 4, 12),
                new PersonListMembershipInfoDto("member", "Member"));

        String json = objectMapper.writeValueAsString(dto);

        assertThat(json)
                .contains("\"name\"")
                .contains("\"familyId\"")
                .contains("\"familyName\"")
                .contains("\"familyRole\"")
                .contains("\"familyRoleLabel\"")
                .contains("\"dateOfBirth\"")
                .contains("\"membershipInfo\"")
                .contains("\"statusCode\"")
                .contains("\"statusLabel\"")
                .doesNotContain("\"contactInfo\"")
                .doesNotContain("\"socialNetwork\"")
                .doesNotContain("\"baptismDate\"")
                .doesNotContain("\"createdBy\"")
                .doesNotContain("\"createdAt\"");
    }
}
