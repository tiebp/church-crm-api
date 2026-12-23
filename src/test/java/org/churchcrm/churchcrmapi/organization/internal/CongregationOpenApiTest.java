package org.churchcrm.churchcrmapi.organization.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.security.enabled=false"
})
class CongregationOpenApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void openApiDocumentContainsCongregationCreateListGetAndBearerSecurity() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/churches/congregation'].post").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].post.security[0]", hasKey("bearer-jwt")))
                .andExpect(jsonPath("$.paths['/churches/congregation'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].get").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].get.security[0]", hasKey("bearer-jwt")))
                .andExpect(jsonPath("$.paths['/churches/congregation'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].get.security[0]", hasKey("bearer-jwt")))
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/churches/congregation'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/churches/congregation'].patch").doesNotExist())
                .andExpect(jsonPath("$.paths['/churches/congregation'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].patch").doesNotExist())
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].post").doesNotExist())
                .andExpect(jsonPath("$.paths['/churches/congregation/{id}'].delete").doesNotExist())
                .andExpect(jsonPath("$.components.securitySchemes['bearer-jwt']").exists())
                .andExpect(jsonPath("$.components.schemas.PostCongregationDto").exists())
                .andExpect(jsonPath("$.components.schemas.CongregationDto").exists())
                .andExpect(jsonPath("$.components.schemas.CongregationSummaryDto").exists())
                .andExpect(jsonPath("$.components.schemas.CongregationSummaryDto.properties.createdAt").doesNotExist());
    }
}
