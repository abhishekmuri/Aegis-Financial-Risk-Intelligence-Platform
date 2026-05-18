package com.aegis.platform.gateway;

import com.aegis.platform.common.security.AegisAuthorities;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest(
        classes = ApiGatewayApplication.class,
        properties = {
                "management.health.redis.enabled=false",
                "aegis.security.enabled=true",
                "aegis.security.oauth2.enabled=false",
                "aegis.gateway.rate-limit.capacity=2",
                "aegis.gateway.rate-limit.anonymous-capacity=2",
                "aegis.gateway.rate-limit.refill-tokens=2",
                "aegis.gateway.rate-limit.refill-period=PT1H"
        }
)
@AutoConfigureMockMvc
class ApiGatewayRateLimitingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void throttlesProtectedGatewayEndpoints() throws Exception {
        mockMvc.perform(get("/api/gateway/status")
                        .with(user("gateway-user").authorities(() -> AegisAuthorities.GATEWAY_READ)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "2"));

        mockMvc.perform(get("/api/gateway/status")
                        .with(user("gateway-user").authorities(() -> AegisAuthorities.GATEWAY_READ)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/gateway/status")
                        .with(user("gateway-user").authorities(() -> AegisAuthorities.GATEWAY_READ)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void actuatorHealthRemainsExemptFromRateLimiting() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
