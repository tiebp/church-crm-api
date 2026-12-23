package org.churchcrm.churchcrmapi.membership.internal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.churchcrm.churchcrmapi.membership.CreateFamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleRepository;
import org.churchcrm.churchcrmapi.utils.JwtTestDsl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.security.enabled=true"
})
@Transactional
class FamilyRoleControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FamilyRoleRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void createWithValidDataReturnsCreatedRoleAndLocation() throws Exception {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);

        var response = mockMvc.perform(post("/membership/family-roles")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.churchId").value(churchId.toString()))
                .andExpect(jsonPath("$.code").value("guardian"))
                .andExpect(jsonPath("$.label").value("Guardian"))
                .andExpect(jsonPath("$.sortOrder").value(40))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdBy").value("user"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedBy").value("user"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();

        FamilyRoleDto created = objectMapper.readValue(
                response.getResponse().getContentAsString(), FamilyRoleDto.class);
        String location = response.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isEqualTo("/membership/family-roles/" + created.id());

        mockMvc.perform(get(location).with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.id().toString()))
                .andExpect(jsonPath("$.code").value("guardian"));
    }

    @Test
    void createAppliesDefaultsWhenOptionalFieldsAreOmitted() throws Exception {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", null);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sortOrder").value(0))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdBy").value("user"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedBy").value("user"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void createIgnoresChurchIdInRequestBody() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID otherChurchId = UUID.randomUUID();
        var body = Map.of(
                "churchId", otherChurchId.toString(),
                "code", "guardian",
                "label", "Guardian",
                "sortOrder", 40);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.churchId").value(churchId.toString()));
    }

    @Test
    void createRejectsInvalidCode() throws Exception {
        var dto = new CreateFamilyRoleDto("Guardian", "Guardian", 40);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(UUID.randomUUID()))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.code").exists());
    }

    @Test
    void createRejectsBlankLabel() throws Exception {
        var dto = new CreateFamilyRoleDto("guardian", "   ", 40);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(UUID.randomUUID()))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.label").exists());
    }

    @Test
    void createRejectsLongLabel() throws Exception {
        var dto = new CreateFamilyRoleDto("guardian", "a".repeat(101), 40);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(UUID.randomUUID()))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.label").exists());
    }

    @Test
    void createRejectsNegativeSortOrder() throws Exception {
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", -1);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(UUID.randomUUID()))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.sortOrder").exists());
    }

    @Test
    void createRejectsDuplicateCodeInSameChurch() throws Exception {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);
        create(churchId, dto);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflictType").value("code"));
    }

    @Test
    void createRejectsDuplicateCodeCaseInsensitively() throws Exception {
        UUID churchId = UUID.randomUUID();
        saveRole(churchId, "Guardian", "Guardian", 40, true);

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new CreateFamilyRoleDto("guardian", "Guardian", 50))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflictType").value("code"));
    }

    @Test
    void createAllowsSameCodeInAnotherChurch() throws Exception {
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);
        create(UUID.randomUUID(), dto);
        UUID otherChurchId = UUID.randomUUID();

        mockMvc.perform(post("/membership/family-roles")
                        .with(admin(otherChurchId))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.churchId").value(otherChurchId.toString()));
    }

    @Test
    void createWithoutJwtReturnsUnauthorized() throws Exception {
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);

        mockMvc.perform(post("/membership/family-roles")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createWithoutAdminRoleReturnsForbidden() throws Exception {
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);

        mockMvc.perform(post("/membership/family-roles")
                        .with(JwtTestDsl.jwt().organization(UUID.randomUUID()).build())
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden());
    }

    @Test
    void listReturnsRolesOrderedBySortOrderIncludingInactive() throws Exception {
        UUID churchId = UUID.randomUUID();
        create(churchId, new CreateFamilyRoleDto("late", "Late", 30));
        create(churchId, new CreateFamilyRoleDto("early", "Early", 10));
        create(churchId, new CreateFamilyRoleDto("middle", "Middle", 20));
        saveRole(churchId, "inactive", "Inactive", 25, false);

        mockMvc.perform(get("/membership/family-roles")
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code").value(
                        contains("early", "middle", "inactive", "late")))
                .andExpect(jsonPath("$[2].active").value(false));
    }

    @Test
    void listExcludesRolesFromAnotherChurch() throws Exception {
        create(UUID.randomUUID(), new CreateFamilyRoleDto("guardian", "Guardian", 40));

        mockMvc.perform(get("/membership/family-roles")
                        .with(user(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/membership/family-roles"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getReturnsRoleFromCallersChurch() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID id = create(churchId, new CreateFamilyRoleDto("guardian", "Guardian", 40));

        mockMvc.perform(get("/membership/family-roles/" + id)
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.churchId").value(churchId.toString()))
                .andExpect(jsonPath("$.code").value("guardian"))
                .andExpect(jsonPath("$.label").value("Guardian"));
    }

    @Test
    void getReturnsNotFoundForMissingRole() throws Exception {
        mockMvc.perform(get("/membership/family-roles/" + UUID.randomUUID())
                        .with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void getReturnsNotFoundForRoleInAnotherChurch() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID id = create(churchId, new CreateFamilyRoleDto("guardian", "Guardian", 40));

        mockMvc.perform(get("/membership/family-roles/" + id)
                        .with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("Guardian"))));
    }

    @Test
    void getWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/membership/family-roles/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    private RequestPostProcessor admin(UUID churchId) {
        return JwtTestDsl.jwt().organization(churchId).admin().build();
    }

    private RequestPostProcessor user(UUID churchId) {
        return JwtTestDsl.jwt().organization(churchId).build();
    }

    private UUID create(UUID churchId, CreateFamilyRoleDto dto) throws Exception {
        var response = mockMvc.perform(post("/membership/family-roles")
                        .with(admin(churchId))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readValue(
                response.getResponse().getContentAsString(), FamilyRoleDto.class).id();
    }

    private void saveRole(
            UUID churchId, String code, String label, int sortOrder, boolean active) {
        var role = new FamilyRole();
        role.setChurchId(churchId);
        role.setCode(code);
        role.setLabel(label);
        role.setSortOrder(sortOrder);
        role.setActive(active);
        repository.saveAndFlush(role);
    }
}
