package com.aegis.platform.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = ApiGatewayApplication.class,
        properties = {
                "management.health.redis.enabled=false",
                "aegis.security.enabled=true",
                "aegis.security.oauth2.enabled=true",
                "aegis.security.oauth2.secret-ref=literal:base64:MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "aegis.security.oauth2.required-scopes[0]=platform.api"
        }
)
@AutoConfigureMockMvc
class ApiGatewayAuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void rejectsMissingBearerToken() throws Exception {
        mockMvc.perform(get("/api/gateway/status"))
                .andExpect(status().isUnauthorized());
    }
}
