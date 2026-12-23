package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.utils.JwtTestDsl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.security.enabled=true"
})
@Transactional
class FamilySearchControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void searchReturnsPagedFamiliesScopedToChurchAndFiltersByName() throws Exception {
        UUID churchX = createChurchWithMain();
        UUID churchY = createChurchWithMain();
        createFamily(churchX, "Doe Family");
        createFamily(churchX, "Smith Family");
        createFamily(churchY, "Doe Family");

        mockMvc.perform(get("/membership/families")
                        .with(user(churchX))
                        .param("name", "Doe Family")
                        .param("page", "1")
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Doe Family"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void searchMatchesNameCaseInsensitivelyWithPartialFragment() throws Exception {
        UUID churchId = createChurchWithMain();
        createFamily(churchId, "Doe Family");
        createFamily(churchId, "Smith Family");

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId))
                        .param("name", "dOe fa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Doe Family"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void searchDefaultsToOldestUpdatedFirstAndTwentyRows() throws Exception {
        UUID churchId = createChurchWithMain();
        Instant oldest = Instant.parse("2026-01-01T10:00:00Z");
        createFamily(churchId, "Zeta", oldest.plusSeconds(20));
        createFamily(churchId, "Alpha", oldest.plusSeconds(10));
        createFamily(churchId, "Beta", oldest);

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name").value(
                        org.hamcrest.Matchers.contains("Beta", "Alpha", "Zeta")))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void searchSortsByNameWhenRequested() throws Exception {
        UUID churchId = createChurchWithMain();
        createFamily(churchId, "Zeta");
        createFamily(churchId, "Alpha");
        createFamily(churchId, "Beta");

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId))
                        .param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name").value(
                        org.hamcrest.Matchers.contains("Zeta", "Beta", "Alpha")));
    }

    @Test
    void searchReturnsEmptyPageForNoMatches() throws Exception {
        UUID churchId = createChurchWithMain();
        createFamily(churchId, "Doe Family");

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId))
                        .param("name", "missing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void listResponseOmitsRosterAndAuditFields() throws Exception {
        UUID churchId = createChurchWithMain();
        createFamily(churchId, "Doe Family");

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].congregationId")
                        .value(mainCongregationId(churchId).toString()))
                .andExpect(jsonPath("$.content[0].people").doesNotExist())
                .andExpect(jsonPath("$.content[0].createdBy").doesNotExist())
                .andExpect(jsonPath("$.content[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$.content[0].updatedBy").doesNotExist())
                .andExpect(jsonPath("$.content[0].updatedAt").doesNotExist());
    }

    @Test
    void searchWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/membership/families"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void searchClampsConfiguredPagingAndRejectsInvalidSort() throws Exception {
        UUID churchId = createChurchWithMain();

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId))
                        .param("page", "-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId))
                        .param("pageSize", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));

        mockMvc.perform(get("/membership/families")
                        .with(user(churchId))
                        .param("sort", "churchId,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.allowedFields").isArray())
                .andExpect(jsonPath("$.allowedFields[0]").value("name"));
    }

    private RequestPostProcessor user(UUID churchId) {
        return JwtTestDsl.jwt().organization(churchId).build();
    }

    private UUID createFamily(UUID churchId, String name) {
        return createFamily(churchId, name, Instant.now());
    }

    private UUID createFamily(UUID churchId, String name, Instant updatedAt) {
        UUID familyId = UUID.randomUUID();
        Timestamp timestamp = Timestamp.from(updatedAt);
        UUID congregationId = mainCongregationId(churchId);
        jdbcTemplate.update("""
                INSERT INTO membership.families
                    (id, church_id, congregation_id, name, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, familyId, churchId, congregationId, name, timestamp, timestamp);
        return familyId;
    }

    private UUID createChurchWithMain() {
        UUID churchId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO organization.churches (id, name, host_name) VALUES (?, ?, ?)",
                churchId, "Test Church", "church-" + churchId);
        jdbcTemplate.update("""
                INSERT INTO organization.congregations (id, church_id, name, is_main)
                VALUES (?, ?, 'Main Congregation', true)
                """, UUID.randomUUID(), churchId);
        return churchId;
    }

    private UUID mainCongregationId(UUID churchId) {
        return jdbcTemplate.queryForObject("""
                SELECT id FROM organization.congregations
                WHERE church_id = ? AND is_main = true
                """, UUID.class, churchId);
    }
}
