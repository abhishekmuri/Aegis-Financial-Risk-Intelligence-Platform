package com.aegis.platform.gateway;

import com.aegis.platform.common.security.AegisAuthorities;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = ApiGatewayApplication.class,
        properties = {
                "management.health.redis.enabled=false",
                "aegis.security.enabled=true",
                "aegis.security.oauth2.enabled=false"
        }
)
@AutoConfigureMockMvc
class ApiGatewayAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void rejectsTokenWithoutGatewayEntitlement() throws Exception {
        mockMvc.perform(get("/api/gateway/status")
                        .with(user("risk-user").authorities(() -> AegisAuthorities.RISK_READ)))
                .andExpect(status().isForbidden());
    }

    @Test
    void allowsGatewayReadAuthority() throws Exception {
        mockMvc.perform(get("/api/gateway/status")
                        .with(user("gateway-user").authorities(() -> AegisAuthorities.GATEWAY_READ)))
                .andExpect(status().isOk());
    }
}
