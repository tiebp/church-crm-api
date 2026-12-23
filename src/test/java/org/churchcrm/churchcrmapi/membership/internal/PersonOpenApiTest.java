package org.churchcrm.churchcrmapi.membership.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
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
    void openApiDocumentContainsFlatPersonCreationSearchAndDetailRead() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/membership/people'].post").exists())
                .andExpect(jsonPath("$.paths['/membership/people'].get").exists())
                .andExpect(jsonPath("$.paths['/membership/people'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/people'].patch").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/people'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/people'].get.parameters[*].name",
                        hasItems("name", "familyId", "familyRole", "statusCode", "page", "pageSize", "sort")))
                .andExpect(jsonPath("$.paths['/membership/people'].get.parameters[?(@.name == 'name')].description",
                        hasItem("Case-insensitive first, middle, or last name fragment")))
                .andExpect(jsonPath("$.paths['/membership/people'].get.parameters[?(@.name == 'familyRole')].description",
                        hasItem("Family role code filter; unknown codes return an empty page")))
                .andExpect(jsonPath("$.paths['/membership/people'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/membership/people'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/membership/people'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/membership/people/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/membership/people/{id}'].post").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/people/{id}'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/people/{id}'].patch").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/people/{id}'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families/{familyId}/people']").doesNotExist())
                .andExpect(jsonPath("$.paths['/people/{id}']").doesNotExist());
    }

    @Test
    void openApiWriteContractUsesPostDtosWithoutServerControlledFields() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto").exists())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.familyId").exists())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.familyRole").exists())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.familyRole.description")
                        .value("Family role code configured and active for the caller's church"))
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.dateOfBirth").exists())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.contactInfo").exists())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.membershipInfo").exists())
                .andExpect(jsonPath("$.components.schemas.PostPersonDto.properties.churchId").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.PostPersonMembershipInfoDto.properties.statusLabel")
                        .doesNotExist())
                .andExpect(jsonPath("$.components.schemas.CreatePersonDto").doesNotExist());
    }

    @Test
    void openApiReadContractDocumentsPersonDtoAndResolvedFields() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.PersonDto").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.id").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.churchId").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyId").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyName").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyRole").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyRoleLabel").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.dateOfBirth").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.contactInfo").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.membershipInfo").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.createdBy").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.createdAt").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.updatedBy").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.updatedAt").exists())
                .andExpect(jsonPath("$.components.schemas.PersonMembershipInfoDto.properties.statusLabel")
                        .exists());
    }

    @Test
    void openApiReadContractDocumentsPersonListItemWithoutDetailFields() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.id").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.familyId").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.familyName").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.familyRole").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.familyRoleLabel").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.dateOfBirth").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.membershipInfo").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.contactInfo")
                        .doesNotExist())
                .andExpect(jsonPath("$.components.schemas.PersonListItemDto.properties.createdBy")
                        .doesNotExist())
                .andExpect(jsonPath("$.components.schemas.PersonListMembershipInfoDto").exists())
                .andExpect(jsonPath("$.components.schemas.PersonListMembershipInfoDto.properties.statusCode")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PersonListMembershipInfoDto.properties.statusLabel")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto").exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto.properties.content")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto.properties.page")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto.properties.size")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto.properties.totalElements")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto.properties.totalPages")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto.properties.first")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponsePersonListItemDto.properties.last")
                        .exists());
    }
}
