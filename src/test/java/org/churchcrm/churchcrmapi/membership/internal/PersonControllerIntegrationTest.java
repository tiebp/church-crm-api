package org.churchcrm.churchcrmapi.membership.internal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.persistence.EntityManager;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.utils.JwtTestDsl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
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
class PersonControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private EntityManager entityManager;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void createReturnsCreatedPersonWithResolvedFamilyNameStatusLabelAndAudit() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        var response = mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPersonBody(familyId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.churchId").value(churchId.toString()))
                .andExpect(jsonPath("$.familyId").value(familyId.toString()))
                .andExpect(jsonPath("$.familyName").value("Doe Family"))
                .andExpect(jsonPath("$.name.firstName").value("Jane"))
                .andExpect(jsonPath("$.name.middleName").value("Ann"))
                .andExpect(jsonPath("$.name.lastName").value("Doe"))
                .andExpect(jsonPath("$.familyRole").value("wife"))
                .andExpect(jsonPath("$.familyRoleLabel").value("Wife"))
                .andExpect(jsonPath("$.dateOfBirth").value("1985-04-12"))
                .andExpect(jsonPath("$.contactInfo.cellPhone").value("+1 555 0100"))
                .andExpect(jsonPath("$.contactInfo.homePhone").value("+1 555 0101"))
                .andExpect(jsonPath("$.contactInfo.workPhone").value("+1 555 0102"))
                .andExpect(jsonPath("$.contactInfo.email").value("jane.doe@example.com"))
                .andExpect(jsonPath("$.contactInfo.socialNetwork.facebook").value("jane.doe"))
                .andExpect(jsonPath("$.contactInfo.socialNetwork.instagram").value("janedoe"))
                .andExpect(jsonPath("$.membershipInfo.statusCode").value("guest"))
                .andExpect(jsonPath("$.membershipInfo.statusLabel").value("Guest"))
                .andExpect(jsonPath("$.membershipInfo.baptismDate").value("2000-01-01"))
                .andExpect(jsonPath("$.membershipInfo.membershipDate").value("2010-06-20"))
                .andExpect(jsonPath("$.membershipInfo.friendDate").value("2019-01-01"))
                .andExpect(jsonPath("$.createdBy").value("user"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedBy").value("user"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();

        PersonDto created = objectMapper.readValue(
                response.getResponse().getContentAsString(), PersonDto.class);

        assertThat(response.getResponse().getHeader("Location"))
                .isEqualTo("/membership/people/" + created.id());
        assertThat(personCount(churchId)).isEqualTo(1);
        assertThat(socialNetworksJson(created.id()))
                .contains("\"facebook\"")
                .contains("\"jane.doe\"")
                .contains("\"instagram\"")
                .contains("\"janedoe\"");
    }

    @Test
    void createWithOnlyRequiredFieldsLeavesOptionalValuesNull() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        var response = mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "Doe"},
                                "familyRole": "other",
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name.firstName").value(nullValue()))
                .andExpect(jsonPath("$.name.middleName").value(nullValue()))
                .andExpect(jsonPath("$.dateOfBirth").value(nullValue()))
                .andExpect(jsonPath("$.contactInfo").value(nullValue()))
                .andExpect(jsonPath("$.membershipInfo.baptismDate").value(nullValue()))
                .andExpect(jsonPath("$.membershipInfo.membershipDate").value(nullValue()))
                .andExpect(jsonPath("$.membershipInfo.friendDate").value(nullValue()))
                .andExpect(jsonPath("$.familyRoleLabel").value("Other"))
                .andExpect(jsonPath("$.membershipInfo.statusLabel").value("Guest"))
                .andReturn();

        PersonDto created = objectMapper.readValue(
                response.getResponse().getContentAsString(), PersonDto.class);
        assertThat(socialNetworksJson(created.id())).isNull();
    }

    @Test
    void createWithoutJwtReturnsUnauthorizedAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPersonBody(familyId)))
                .andExpect(status().isUnauthorized());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithRoleLessJwtReturnsCreated() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(JwtTestDsl.jwt().organization(churchId).build())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPersonBody(familyId)))
                .andExpect(status().isCreated());
    }

    @Test
    void createIgnoresChurchIdInRequestBody() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID otherChurchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        String body = personBody(familyId, """
                "churchId": "%s",
                "name": {"lastName": "Doe"},
                "familyRole": "other",
                "membershipInfo": {"statusCode": "guest"}
                """.formatted(otherChurchId));

        var response = mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.churchId").value(churchId.toString()))
                .andReturn();

        PersonDto created = objectMapper.readValue(
                response.getResponse().getContentAsString(), PersonDto.class);
        UUID persistedChurchId = jdbcTemplate.queryForObject(
                "SELECT church_id FROM membership.people WHERE id = ?", UUID.class, created.id());
        assertThat(persistedChurchId).isEqualTo(churchId);
    }

    @Test
    void createTrimsAndNormalizesBlankOptionalValues() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {
                                  "firstName": "  Jane  ",
                                  "middleName": "   ",
                                  "lastName": "  Doe  "
                                },
                                "familyRole": "other",
                                "contactInfo": {
                                  "cellPhone": "   ",
                                  "homePhone": "",
                                  "workPhone": " ",
                                  "email": "   "
                                },
                                "membershipInfo": {"statusCode": " guest "}
                                """)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name.firstName").value("Jane"))
                .andExpect(jsonPath("$.name.middleName").value(nullValue()))
                .andExpect(jsonPath("$.name.lastName").value("Doe"))
                .andExpect(jsonPath("$.contactInfo.cellPhone").value(nullValue()))
                .andExpect(jsonPath("$.contactInfo.homePhone").value(nullValue()))
                .andExpect(jsonPath("$.contactInfo.workPhone").value(nullValue()))
                .andExpect(jsonPath("$.contactInfo.email").value(nullValue()))
                .andExpect(jsonPath("$.membershipInfo.statusCode").value("guest"));
    }

    @Test
    void createWithMissingFamilyIdReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": {"lastName": "Doe"},
                                  "familyRole": "other",
                                  "membershipInfo": {"statusCode": "guest"}
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.familyId").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithNonexistentFamilyReturnsNotFoundAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPersonBody(familyId)))
                .andExpect(status().isNotFound());

        assertThat(personCount(churchId)).isZero();
        assertThat(familyCount(churchId)).isZero();
    }

    @Test
    void createWithCrossTenantFamilyReturnsNotFoundWithoutDisclosingFamily() throws Exception {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyY = createFamily(churchY, "Secret Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchX))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPersonBody(familyY)))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("Secret Family"))));

        assertThat(personCount(churchX)).isZero();
        assertThat(personCount(churchY)).isZero();
    }

    @Test
    void createWithUnknownStatusReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBodyWithStatus(familyId, "unknown_status")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['membershipInfo.statusCode']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithInactiveStatusReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createInactiveStatus(churchId, "inactive_status", "Inactive");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBodyWithStatus(familyId, "inactive_status")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['membershipInfo.statusCode']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithFutureDateOfBirthReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        String body = personBody(familyId, """
                "name": {"lastName": "Doe"},
                "familyRole": "other",
                "dateOfBirth": "%s",
                "membershipInfo": {"statusCode": "guest"}
                """.formatted(LocalDate.now().plusDays(1)));

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dateOfBirth").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithMultipleInvalidFieldsReturnsAllErrorsInOneResponse() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        LocalDate future = LocalDate.now().plusDays(1);
        String body = personBody(familyId, """
                "name": {"lastName": "Doe"},
                "familyRole": "other",
                "dateOfBirth": "%s",
                "contactInfo": {
                  "socialNetwork": {"myspace": "jane.doe"}
                },
                "membershipInfo": {
                  "statusCode": "guest",
                  "baptismDate": "%s"
                }
                """.formatted(future, future));

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dateOfBirth").exists())
                .andExpect(jsonPath("$.fieldErrors['membershipInfo.baptismDate']").exists())
                .andExpect(jsonPath("$.fieldErrors['contactInfo.socialNetwork']").exists())
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder(
                        "dateOfBirth",
                        "membershipInfo.baptismDate",
                        "contactInfo.socialNetwork")));

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithFutureMembershipDateReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        String body = personBody(familyId, """
                "name": {"lastName": "Doe"},
                "familyRole": "other",
                "membershipInfo": {
                  "statusCode": "guest",
                  "baptismDate": "%s"
                }
                """.formatted(LocalDate.now().plusDays(1)));

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['membershipInfo.baptismDate']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithBlankLastNameReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "   "},
                                "familyRole": "other",
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['name.lastName']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithCustomActiveFamilyRoleReturnsResolvedLabel() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createRole(churchId, "guardian", "Guardian", 40, true);

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personWithRoleBody(familyId, "guardian")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.familyRole").value("guardian"))
                .andExpect(jsonPath("$.familyRoleLabel").value("Guardian"))
                .andExpect(jsonPath("$.createdBy").value("user"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void createWithUnknownFamilyRoleReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personWithRoleBody(familyId, "unknown_role")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.familyRole").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithInactiveFamilyRoleReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createRole(churchId, "retired", "Retired", 40, false);

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personWithRoleBody(familyId, "retired")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.familyRole").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithFamilyRoleConfiguredOnlyInAnotherChurchReturnsBadRequestAndPersistsNothing()
            throws Exception {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyX = createFamily(churchX, "Doe Family");
        createRole(churchY, "guardian", "Guardian", 40, true);

        mockMvc.perform(post("/membership/people")
                        .with(user(churchX))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personWithRoleBody(familyX, "guardian")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.familyRole").exists())
                .andExpect(content().string(not(containsString("Guardian"))));

        assertThat(personCount(churchX)).isZero();
        assertThat(personCount(churchY)).isZero();
    }

    @Test
    void createWithUppercaseFamilyRoleReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "Doe"},
                                "familyRole": "Husband",
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.familyRole").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithInvalidEmailReturnsBadRequestFieldError() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "Doe"},
                                "familyRole": "other",
                                "contactInfo": {"email": "not-an-email"},
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['contactInfo.email']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithInvalidPhoneReturnsBadRequestFieldError() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "Doe"},
                                "familyRole": "other",
                                "contactInfo": {"cellPhone": "12"},
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['contactInfo.cellPhone']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithUnknownSocialNetworkReturnsBadRequestFieldErrorAndPersistsNothing() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "Doe"},
                                "familyRole": "other",
                                "contactInfo": {"socialNetwork": {"myspace": "jane.doe"}},
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['contactInfo.socialNetwork']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithBlankSocialNetworkHandleReturnsBadRequestFieldError() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "Doe"},
                                "familyRole": "other",
                                "contactInfo": {"socialNetwork": {"facebook": "   "}},
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['contactInfo.socialNetwork']").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithMalformedDateReturnsBadRequestFieldError() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personBody(familyId, """
                                "name": {"lastName": "Doe"},
                                "familyRole": "other",
                                "dateOfBirth": "12/04/1985",
                                "membershipInfo": {"statusCode": "guest"}
                                """)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dateOfBirth").exists());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void createWithEmptySocialNetworkPersistsNoRows() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        String body = personBody(familyId, """
                "name": {"lastName": "Doe"},
                "familyRole": "other",
                "contactInfo": {"email": "jane.doe@example.com", "socialNetwork": {}},
                "membershipInfo": {"statusCode": "guest"}
                """);

        var response = mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        PersonDto created = objectMapper.readValue(
                response.getResponse().getContentAsString(), PersonDto.class);
        assertThat(socialNetworksJson(created.id())).isNull();
    }

    @Test
    void createDoesNotCreateAFamilyFromTheLastName() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        String body = personBody(familyId, """
                "name": {"lastName": "Completely Different"},
                "familyRole": "other",
                "membershipInfo": {"statusCode": "guest"}
                """);

        mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        assertThat(familyCount(churchId)).isEqualTo(1);
    }

    @Test
    void oldNestedPersonCreationRouteIsGone() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");

        mockMvc.perform(post("/membership/families/{familyId}/people", familyId)
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPersonBody(familyId)))
                .andExpect(status().isNotFound());

        assertThat(personCount(churchId)).isZero();
    }

    @Test
    void oldPersonReadRouteIsGone() throws Exception {
        mockMvc.perform(get("/people/" + UUID.randomUUID())
                        .with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void getReturnsPersonWithResolvedFamilyNameAndStatusLabel() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        UUID personId = createPerson(churchId, familyId);

        mockMvc.perform(get("/membership/people/" + personId)
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(personId.toString()))
                .andExpect(jsonPath("$.churchId").value(churchId.toString()))
                .andExpect(jsonPath("$.familyId").value(familyId.toString()))
                .andExpect(jsonPath("$.familyName").value("Doe Family"))
                .andExpect(jsonPath("$.name.firstName").value("Jane"))
                .andExpect(jsonPath("$.name.lastName").value("Doe"))
                .andExpect(jsonPath("$.familyRole").value("wife"))
                .andExpect(jsonPath("$.familyRoleLabel").value("Wife"))
                .andExpect(jsonPath("$.membershipInfo.statusCode").value("guest"))
                .andExpect(jsonPath("$.membershipInfo.statusLabel").value("Guest"))
                .andExpect(jsonPath("$.contactInfo.socialNetwork.facebook").value("jane.doe"))
                .andExpect(jsonPath("$.createdBy").value("user"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void getResolvesInactiveStatusLabels() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createInactiveStatus(churchId, "retired", "Retired");
        createRole(churchId, "other", "Other", 3, true);
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName("Jane", null, "Doe"));
        person.setFamilyRole("other");
        person.setMembershipInfo(new PersonMembershipInfo("retired", null, null, null));
        UUID personId = personRepository.saveAndFlush(person).getId();
        entityManager.clear();

        mockMvc.perform(get("/membership/people/" + personId)
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.familyRole").value("other"))
                .andExpect(jsonPath("$.familyRoleLabel").value("Other"))
                .andExpect(jsonPath("$.membershipInfo.statusCode").value("retired"))
                .andExpect(jsonPath("$.membershipInfo.statusLabel").value("Retired"));
    }

    @Test
    void getResolvesInactiveFamilyRoleLabels() throws Exception {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createRole(churchId, "guardian", "Guardian", 40, true);
        UUID personId = createPerson(churchId, familyId, "guardian");
        jdbcTemplate.update("""
                UPDATE membership.family_roles
                SET active = false
                WHERE church_id = ? AND code = ?
                """, churchId, "guardian");
        entityManager.clear();

        mockMvc.perform(get("/membership/people/" + personId)
                        .with(user(churchId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.familyRole").value("guardian"))
                .andExpect(jsonPath("$.familyRoleLabel").value("Guardian"));
    }

    @Test
    void getWithoutJwtReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/membership/people/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getReturnsNotFoundForMissingPerson() throws Exception {
        mockMvc.perform(get("/membership/people/" + UUID.randomUUID())
                        .with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void getReturnsNotFoundForCrossChurchPersonWithoutDisclosure() throws Exception {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyId = createFamily(churchX, "Doe Family");
        UUID personId = createPerson(churchX, familyId);

        mockMvc.perform(get("/membership/people/" + personId)
                        .with(user(churchY)))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("Doe"))));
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

    private void createInactiveStatus(UUID churchId, String code, String label) {
        jdbcTemplate.update("""
                INSERT INTO membership.membership_statuses
                    (id, church_id, code, label, sort_order, is_default, active,
                     created_at, updated_at)
                VALUES (?, ?, ?, ?, 0, false, false, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), churchId, code, label);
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

    private UUID createPerson(UUID churchId, UUID familyId) throws Exception {
        var response = mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPersonBody(familyId)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readValue(
                response.getResponse().getContentAsString(), PersonDto.class).id();
    }

    private UUID createPerson(UUID churchId, UUID familyId, String familyRole) throws Exception {
        var response = mockMvc.perform(post("/membership/people")
                        .with(user(churchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(personWithRoleBody(familyId, familyRole)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readValue(
                response.getResponse().getContentAsString(), PersonDto.class).id();
    }

    private String personWithRoleBody(UUID familyId, String familyRole) {
        return personBody(familyId, """
                "name": {"lastName": "Doe"},
                "familyRole": "%s",
                "membershipInfo": {"statusCode": "guest"}
                """.formatted(familyRole));
    }

    private String personBody(UUID familyId, String fields) {
        return """
                {
                  "familyId": "%s",
                  %s
                }
                """.formatted(familyId, fields);
    }

    private String fullPersonBody(UUID familyId) {
        return personBody(familyId, """
                "name": {
                  "firstName": "Jane",
                  "middleName": "Ann",
                  "lastName": "Doe"
                },
                "familyRole": "wife",
                "dateOfBirth": "1985-04-12",
                "contactInfo": {
                  "cellPhone": "+1 555 0100",
                  "homePhone": "+1 555 0101",
                  "workPhone": "+1 555 0102",
                  "email": "jane.doe@example.com",
                  "socialNetwork": {
                    "facebook": "jane.doe",
                    "instagram": "janedoe"
                  }
                },
                "membershipInfo": {
                  "statusCode": "guest",
                  "baptismDate": "2000-01-01",
                  "membershipDate": "2010-06-20",
                  "friendDate": "2019-01-01"
                }
                """);
    }

    private String personBodyWithStatus(UUID familyId, String statusCode) {
        return personBody(familyId, """
                "name": {"lastName": "Doe"},
                "familyRole": "other",
                "membershipInfo": {"statusCode": "%s"}
                """.formatted(statusCode));
    }

    private long personCount(UUID churchId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM membership.people WHERE church_id = ?", Long.class, churchId);
        return count == null ? 0 : count;
    }

    private long familyCount(UUID churchId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM membership.families WHERE church_id = ?", Long.class, churchId);
        return count == null ? 0 : count;
    }

    private String socialNetworksJson(UUID personId) {
        return jdbcTemplate.queryForObject(
                "SELECT social_networks::text FROM membership.people WHERE id = ?",
                String.class,
                personId);
    }
}
