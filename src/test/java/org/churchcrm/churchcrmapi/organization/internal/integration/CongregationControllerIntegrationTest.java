package org.churchcrm.churchcrmapi.organization.internal.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.security.enabled=true"
})
@Transactional
class CongregationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void adminCreateReturnsCreatedDetailIgnoresClientScopeAndNormalizesAddress() throws Exception {
        UUID churchId = createChurch();
        UUID otherChurchId = createChurch();
        UUID existingMainId = insertCongregation(churchId, "Main", true);

        var response = mockMvc.perform(post("/churches/congregation")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content("""
                                {
                                  "churchId":"%s",
                                  "isMain":true,
                                  "name":"  North Campus  ",
                                  "address":{
                                    "line1":"  123 Main Street  ",
                                    "line2":"   ",
                                    "city":"  Springfield  ",
                                    "postalCode":"   "
                                  }
                                }
                                """.formatted(otherChurchId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.churchId").value(churchId.toString()))
                .andExpect(jsonPath("$.name").value("North Campus"))
                .andExpect(jsonPath("$.isMain").value(false))
                .andExpect(jsonPath("$.address.line1").value("123 Main Street"))
                .andExpect(jsonPath("$.address.line2").value(nullValue()))
                .andExpect(jsonPath("$.address.city").value("Springfield"))
                .andExpect(jsonPath("$.address.postalCode").value(nullValue()))
                .andExpect(jsonPath("$.createdBy").value("user"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedBy").value("user"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();

        CongregationDto created = objectMapper.readValue(
                response.getResponse().getContentAsString(), CongregationDto.class);
        assertThat(response.getResponse().getHeader("Location"))
                .endsWith("/churches/congregation/" + created.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT church_id FROM organization.congregations WHERE id = ?",
                UUID.class, created.id())).isEqualTo(churchId);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_main FROM organization.congregations WHERE id = ?",
                Boolean.class, created.id())).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_main FROM organization.congregations WHERE id = ?",
                Boolean.class, existingMainId)).isTrue();
    }

    @Test
    void adminCreateWithoutAddressReturnsNullAddress() throws Exception {
        UUID churchId = createChurch();

        mockMvc.perform(post("/churches/congregation")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content("""
                                {"name":"North Campus"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.address").value(nullValue()));
    }

    @Test
    void endpointsRequireAuthentication() throws Exception {
        mockMvc.perform(post("/churches/congregation")
                        .contentType("application/json")
                        .content("""
                                {"name":"North Campus"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/churches/congregation"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/churches/congregation/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createRejectsRoleLessJwtWithForbidden() throws Exception {
        UUID churchId = createChurch();

        mockMvc.perform(post("/churches/congregation")
                        .with(user(churchId))
                        .contentType("application/json")
                        .content("""
                                {"name":"North Campus"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void createValidationFailureReturnsBadRequestAndPersistsNothing() throws Exception {
        UUID churchId = createChurch();

        mockMvc.perform(post("/churches/congregation")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content("""
                                {"name":"ab"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        assertThat(congregationCount(churchId)).isZero();
    }

    @Test
    void listOrdersMainFirstThenNameAndIsolatesChurches() throws Exception {
        UUID churchId = createChurch();
        UUID otherChurchId = createChurch();
        insertCongregation(churchId, "Zion", true);
        insertCongregation(otherChurchId, "Other Church Main", true);

        mockMvc.perform(post("/churches/congregation")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content("""
                                {"name":"North Campus"}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/churches/congregation")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content("""
                                {"name":"Alpha"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/churches/congregation")
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[*].name", contains("Zion", "Alpha", "North Campus")))
                .andExpect(jsonPath("$[*].churchId", contains(
                        churchId.toString(), churchId.toString(), churchId.toString())))
                .andExpect(jsonPath("$[0].isMain").value(true))
                .andExpect(jsonPath("$[1].isMain").value(false))
                .andExpect(jsonPath("$[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$[0].createdBy").doesNotExist());
    }

    @Test
    void getReturnsScopedCongregationAndHidesUnknownOrCrossChurch() throws Exception {
        UUID churchId = createChurch();
        UUID otherChurchId = createChurch();
        UUID id = insertCongregation(churchId, "North Campus", false);

        mockMvc.perform(get("/churches/congregation/" + id)
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.churchId").value(churchId.toString()))
                .andExpect(jsonPath("$.name").value("North Campus"))
                .andExpect(jsonPath("$.isMain").value(false))
                .andExpect(jsonPath("$.createdBy").doesNotExist())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        mockMvc.perform(get("/churches/congregation/" + UUID.randomUUID())
                        .with(user(churchId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/churches/congregation/" + id)
                        .with(user(otherChurchId)))
                .andExpect(status().isNotFound())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("North Campus"))));
    }

    private UUID createChurch() {
        UUID churchId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO organization.churches (id, name, host_name) VALUES (?, ?, ?)",
                churchId, "Test Church", "church-" + churchId);
        return churchId;
    }

    private UUID insertCongregation(UUID churchId, String name, boolean isMain) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO organization.congregations (id, church_id, name, is_main)
                VALUES (?, ?, ?, ?)
                """, id, churchId, name, isMain);
        return id;
    }

    private long congregationCount(UUID churchId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM organization.congregations WHERE church_id = ?",
                Long.class, churchId);
        return count == null ? 0 : count;
    }

    private RequestPostProcessor user(UUID churchId) {
        return JwtTestDsl.jwt().organization(churchId).build();
    }

    private RequestPostProcessor admin(UUID churchId) {
        return JwtTestDsl.jwt().organization(churchId).admin().build();
    }
}
