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
class FamilyOpenApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void openApiDocumentContainsFamilyCreationSearchDetailReadAndPatch() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/membership/families'].post").exists())
                .andExpect(jsonPath("$.paths['/membership/families'].get").exists())
                .andExpect(jsonPath("$.paths['/membership/families'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families'].patch").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families'].get.parameters[*].name",
                        hasItems("name", "page", "pageSize", "sort")))
                .andExpect(jsonPath("$.paths['/membership/families'].get.parameters[?(@.name == 'name')].description",
                        hasItem("Case-insensitive family name fragment")))
                .andExpect(jsonPath("$.paths['/membership/families'].get.parameters[?(@.name == 'page')].description",
                        hasItem("One-based page index (1..N)")))
                .andExpect(jsonPath("$.paths['/membership/families'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/membership/families'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/membership/families'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].post").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].patch").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].patch.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].patch.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].patch.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].patch.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].patch.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].patch.responses['500']").exists())
                .andExpect(jsonPath("$.paths['/membership/families/{id}'].delete").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.PostFamilyDto").exists())
                .andExpect(jsonPath("$.components.schemas.PostFamilyDto.properties.congregationId").exists())
                .andExpect(jsonPath("$.components.schemas.PatchFamilyDto").exists())
                .andExpect(jsonPath("$.components.schemas.PatchFamilyDto.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.PatchFamilyDto.properties.congregationId").exists())
                .andExpect(jsonPath("$.components.schemas.PatchFamilyDto.required", hasItem("name")))
                .andExpect(jsonPath("$.components.schemas.FamilyDto").exists())
                .andExpect(jsonPath("$.components.schemas.FamilyDto.properties.congregationId").exists())
                .andExpect(jsonPath("$.components.schemas.FamilyDto.properties.people").exists())
                .andExpect(jsonPath("$.components.schemas.FamilyDto.properties.people.type").value("array"))
                .andExpect(jsonPath("$.components.schemas.FamilyDto.properties.people.items").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyRole").exists())
                .andExpect(jsonPath("$.components.schemas.PersonDto.properties.familyRoleLabel").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto.properties.id").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto.properties.churchId").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto.properties.congregationId").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto.properties.address").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto.properties.weddingDate").exists())
                .andExpect(jsonPath("$.components.schemas.FamilySummaryDto.properties.people").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto").exists())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto.properties.content")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto.properties.page")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto.properties.size")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto.properties.totalElements")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto.properties.totalPages")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto.properties.first")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.PageResponseFamilySummaryDto.properties.last")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.CreateFamilyDto").doesNotExist());
    }

    @Test
    void noOldFamilyListRouteIsDocumented() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/families']").doesNotExist());
    }
}
