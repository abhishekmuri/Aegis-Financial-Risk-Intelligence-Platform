package com.aegis.platform.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = ApiGatewayApplication.class,
        properties = {
                "aegis.security.enabled=false",
                "management.health.redis.enabled=false",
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
        mockMvc.perform(get("/api/gateway/status"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "2"));

        mockMvc.perform(get("/api/gateway/status"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/gateway/status"))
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
