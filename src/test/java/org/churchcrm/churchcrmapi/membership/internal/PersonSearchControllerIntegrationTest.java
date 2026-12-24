package org.churchcrm.churchcrmapi.membership.internal;

import jakarta.persistence.EntityManager;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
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

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.security.enabled=true"
})
@Transactional
class PersonSearchControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void searchReturnsPagedPeopleWithResolvedFamilyNameAndStatusLabels() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        createStatus(churchId, "guest", "Guest", true);
        Instant oldest = Instant.parse("2026-01-01T10:00:00Z");
        UUID janeId = createPerson(
                churchId, familyId, "Jane", "Ann", "Doe", "wife", "member", oldest);
        UUID johnId = createPerson(
                churchId, familyId, "John", null, "Smith", "husband", "guest", oldest.plusSeconds(10));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("page", "1")
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(janeId.toString()))
                .andExpect(jsonPath("$.content[0].name.firstName").value("Jane"))
                .andExpect(jsonPath("$.content[0].name.middleName").value("Ann"))
                .andExpect(jsonPath("$.content[0].name.lastName").value("Doe"))
                .andExpect(jsonPath("$.content[0].familyId").value(familyId.toString()))
                .andExpect(jsonPath("$.content[0].familyName").value("Doe Family"))
                .andExpect(jsonPath("$.content[0].familyRole").value("wife"))
                .andExpect(jsonPath("$.content[0].familyRoleLabel").value("Wife"))
                .andExpect(jsonPath("$.content[0].dateOfBirth").value(nullValue()))
                .andExpect(jsonPath("$.content[0].membershipInfo.statusCode").value("member"))
                .andExpect(jsonPath("$.content[0].membershipInfo.statusLabel").value("Member"))
                .andExpect(jsonPath("$.content[0].contactInfo").doesNotExist())
                .andExpect(jsonPath("$.content[0].createdBy").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("page", "2")
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(johnId.toString()))
                .andExpect(jsonPath("$.content[0].familyName").value("Doe Family"))
                .andExpect(jsonPath("$.content[0].familyRoleLabel").value("Husband"))
                .andExpect(jsonPath("$.content[0].membershipInfo.statusLabel").value("Guest"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void searchDefaultsToOldestUpdatedFirst() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        Instant oldest = Instant.parse("2026-01-01T10:00:00Z");
        createPerson(
                churchId, familyId, "John", null, "Doe", "husband", "member",
                oldest.plusSeconds(20));
        createPerson(
                churchId, familyId, "Amy", null, "Doe", "child", "member",
                oldest);
        createPerson(
                churchId, familyId, "Zoe", null, "Adams", "other", "member",
                oldest.plusSeconds(10));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name.firstName").value("Amy"))
                .andExpect(jsonPath("$.content[1].name.firstName").value("Zoe"))
                .andExpect(jsonPath("$.content[2].name.firstName").value("John"));
    }

    @Test
    void searchSortsByNameWhenRequested() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        createPerson(churchId, familyId, "John", null, "Doe", "husband", "member");
        createPerson(churchId, familyId, "Amy", null, "Doe", "child", "member");
        createPerson(churchId, familyId, "Zoe", null, "Adams", "other", "member");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name.lastName").value("Doe"))
                .andExpect(jsonPath("$.content[0].name.firstName").value("John"))
                .andExpect(jsonPath("$.content[1].name.lastName").value("Doe"))
                .andExpect(jsonPath("$.content[1].name.firstName").value("Amy"))
                .andExpect(jsonPath("$.content[2].name.lastName").value("Adams"))
                .andExpect(jsonPath("$.content[2].name.firstName").value("Zoe"));
    }

    @Test
    void searchMatchesFirstNameCaseInsensitively() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        UUID janeId = createPerson(churchId, familyId, "Jane", "Ann", "Doe", "wife", "member");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("name", "jAnE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(janeId.toString()));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("name", "an"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(janeId.toString()));
    }

    @Test
    void searchMatchesMiddleAndLastNameCaseInsensitively() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        UUID janeId = createPerson(churchId, familyId, "Jane", "Ann", "Doe", "wife", "member");
        UUID johnId = createPerson(churchId, familyId, "John", "Bob", "Smith", "husband", "member");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("name", "ANN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(janeId.toString()));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("name", "sMiTh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(johnId.toString()));
    }

    @Test
    void searchFiltersByFamilyFamilyRoleAndStatusCode() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyA = createFamily(churchId, "Doe Family");
        UUID familyB = createFamily(churchId, "Smith Family");
        createStatus(churchId, "member", "Member", true);
        createStatus(churchId, "guest", "Guest", true);
        UUID janeId = createPerson(churchId, familyA, "Jane", null, "Doe", "wife", "member");
        UUID johnId = createPerson(churchId, familyB, "John", null, "Smith", "husband", "guest");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("familyId", familyA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(janeId.toString()));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("familyRole", "husband"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(johnId.toString()));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("statusCode", "guest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(johnId.toString()));
    }

    @Test
    void searchResolvesInactiveStatusLabels() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "retired", "Retired", false);
        UUID personId = createPerson(churchId, familyId, "Jane", null, "Doe", "other", "retired");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(personId.toString()))
                .andExpect(jsonPath("$.content[0].familyRole").value("other"))
                .andExpect(jsonPath("$.content[0].familyRoleLabel").value("Other"))
                .andExpect(jsonPath("$.content[0].membershipInfo.statusCode").value("retired"))
                .andExpect(jsonPath("$.content[0].membershipInfo.statusLabel").value("Retired"));
    }

    @Test
    void searchResolvesCustomAndInactiveFamilyRoleLabels() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        createRole(churchId, "guardian", "Guardian", 40, true);
        createRole(churchId, "retired_family", "Retired Family", 41, false);
        UUID activeId = createPerson(
                churchId, familyId, "Jane", null, "Doe", "guardian", "member");
        UUID inactiveId = createPerson(
                churchId, familyId, "John", null, "Doe", "retired_family", "member");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("familyRole", "guardian"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(activeId.toString()))
                .andExpect(jsonPath("$.content[0].familyRole").value("guardian"))
                .andExpect(jsonPath("$.content[0].familyRoleLabel").value("Guardian"));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("familyRole", "retired_family"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(inactiveId.toString()))
                .andExpect(jsonPath("$.content[0].familyRole").value("retired_family"))
                .andExpect(jsonPath("$.content[0].familyRoleLabel").value("Retired Family"));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("familyRole", "not_configured"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void searchUnknownStatusReturnsEmptyPage() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        createPerson(churchId, familyId, "Jane", null, "Doe", "wife", "member");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("statusCode", "missing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void searchCrossChurchFamilyReturnsEmptyPageWithoutDisclosure() throws Exception {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyY = createFamily(churchY, "Secret Family");
        createStatus(churchY, "member", "Member", true);
        createPerson(churchY, familyY, "Jane", null, "Secret", "wife", "member");

        mockMvc.perform(get("/membership/people")
                        .with(user(churchX))
                        .param("familyId", familyY.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Secret"))));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchX)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void searchWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/membership/people"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void searchClampsConfiguredPagingRejectsInvalidSortAndTreatsUnknownFamilyRoleAsEmpty()
            throws Exception {
        UUID churchId = UUID.randomUUID();

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("page", "-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("pageSize", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("sort", "churchId,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.allowedFields").isArray())
                .andExpect(jsonPath("$.allowedFields[0]").value("name"));

        mockMvc.perform(get("/membership/people")
                        .with(user(churchId))
                        .param("familyRole", "Husband"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private RequestPostProcessor user(UUID churchId) {
        return JwtTestDsl.jwt().organization(churchId).build();
    }

    private UUID createFamily(UUID churchId, String name) {
        UUID familyId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO membership.families
                    (id, church_id, congregation_id, name, created_at, updated_at)
                VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, familyId, churchId, UUID.randomUUID(), name);
        return familyId;
    }

    private void createStatus(UUID churchId, String code, String label, boolean active) {
        jdbcTemplate.update("""
                INSERT INTO membership.membership_statuses
                    (id, church_id, code, label, sort_order, is_default, active,
                     created_at, updated_at)
                VALUES (?, ?, ?, ?, 0, false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), churchId, code, label, active);
    }

    private void createRole(
            UUID churchId, String code, String label, int sortOrder, boolean active) {
        jdbcTemplate.update("""
                INSERT INTO membership.family_roles
                    (id, church_id, code, label, sort_order, active,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), churchId, code, label, sortOrder, active);
    }

    private void ensureRole(UUID churchId, String roleCode) {
        String label = switch (roleCode) {
            case "husband" -> "Husband";
            case "wife" -> "Wife";
            case "child" -> "Child";
            case "other" -> "Other";
            default -> roleCode;
        };
        int sortOrder = switch (roleCode) {
            case "husband" -> 0;
            case "wife" -> 1;
            case "child" -> 2;
            case "other" -> 3;
            default -> 4;
        };
        createRole(churchId, roleCode, label, sortOrder, true);
    }

    private UUID createPerson(
            UUID churchId,
            UUID familyId,
            String firstName,
            String middleName,
            String lastName,
            String familyRole,
            String statusCode) {
        return createPerson(
                churchId, familyId, firstName, middleName, lastName, familyRole, statusCode, null);
    }

    private UUID createPerson(
            UUID churchId,
            UUID familyId,
            String firstName,
            String middleName,
            String lastName,
            String familyRole,
            String statusCode,
            Instant updatedAt) {
        ensureRole(churchId, familyRole);
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName(firstName, middleName, lastName));
        person.setFamilyRole(familyRole);
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        UUID personId = personRepository.saveAndFlush(person).getId();
        if (updatedAt != null) {
            jdbcTemplate.update(
                    "UPDATE membership.people SET updated_at = ? WHERE id = ?",
                    Timestamp.from(updatedAt),
                    personId);
        }
        entityManager.clear();
        return personId;
    }
}
