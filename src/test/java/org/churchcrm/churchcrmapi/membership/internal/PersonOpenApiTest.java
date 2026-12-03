package org.churchcrm.churchcrmapi.membership.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.security.enabled=false"
})
class PersonOpenApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void openApiDocumentContainsOnlyNestedPersonCreation() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/membership/families/{familyId}/people'].post").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{familyId}/people'].get").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families/{familyId}/people'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families/{familyId}/people'].patch").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families/{familyId}/people'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/people/{id}']").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto").exists())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto.properties.familyRole").exists())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto.properties.dateOfBirth").exists())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto.properties.contactInfo").exists())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto.properties.membershipInfo").exists())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto.properties.churchId").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.id").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.churchId").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyId").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyName").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyRole").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.dateOfBirth").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.contactInfo").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.membershipInfo").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.createdBy").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.createdAt").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.updatedBy").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.updatedAt").exists());
    }

    @Test
    void noPersonReadRouteIsDocumentedOrServed() throws Exception {
        var result = mockMvc.perform(get("/people/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andReturn();

        assertThat(result.getResponse().getStatus()).isNotEqualTo(403);
        assertThat(result.getResponse().getContentAsString()).doesNotContain("Doe");
    }
}
