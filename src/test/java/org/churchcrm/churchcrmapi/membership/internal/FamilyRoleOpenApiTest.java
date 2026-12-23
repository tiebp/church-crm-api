package org.churchcrm.churchcrmapi.membership.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.security.enabled=false"
})
class FamilyRoleOpenApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void openApiDocumentContainsFamilyRolePathsAndSchemas() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/membership/family-roles'].post").exists())
                .andExpect(jsonPath("$.paths['/membership/family-roles'].get").exists())
                .andExpect(jsonPath("$.paths['/membership/family-roles/{id}'].get").exists())
                .andExpect(jsonPath("$.components.schemas.CreateFamilyRoleDto").exists())
                .andExpect(jsonPath("$.components.schemas.FamilyRoleDto").exists());
    }
}
