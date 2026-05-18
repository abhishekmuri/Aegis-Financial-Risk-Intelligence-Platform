package com.aegis.platform.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import com.aegis.platform.common.security.AegisAuthorities;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform",
        exclude = {
                DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class
        }
)
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/gateway")
class GatewayController {

    private final GatewayCatalogUseCase gatewayCatalogUseCase;

    GatewayController(GatewayCatalogUseCase gatewayCatalogUseCase) {
        this.gatewayCatalogUseCase = gatewayCatalogUseCase;
    }

    @GetMapping("/routes")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.GATEWAY_READ + "')")
    Map<String, String> routes() {
        return gatewayCatalogUseCase.routes();
    }

    @GetMapping("/health")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.GATEWAY_READ + "')")
    Map<String, Object> health() {
        return gatewayCatalogUseCase.health();
    }

    @GetMapping("/status")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.GATEWAY_READ + "')")
    Map<String, String> status() {
        return gatewayCatalogUseCase.status();
    }
}

interface GatewayCatalogUseCase {
    Map<String, String> routes();

    Map<String, Object> health();

    Map<String, String> status();
}

@Service
class DefaultGatewayCatalogService implements GatewayCatalogUseCase {

    @Override
    public Map<String, String> routes() {
        return Map.of(
                "ingestion", "http://localhost:8081/api/ingestion/transactions",
                "features", "http://localhost:8082/api/features",
                "fraud", "http://localhost:8083/api/fraud/score",
                "decision", "http://localhost:8084/api/decisions/evaluate",
                "risk", "http://localhost:8085/api/risk/exposures",
                "stress", "http://localhost:8086/api/stress/run",
                "alerts", "http://localhost:8087/api/alerts",
                "cases", "http://localhost:8088/api/cases",
                "models", "http://localhost:8089/api/models/catalog"
        );
    }

    @Override
    public Map<String, Object> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("services", Map.of(
                "ingestion", "UP",
                "features", "UP",
                "fraud", "UP",
                "decision", "UP",
                "risk", "UP",
                "stress", "UP",
                "alerts", "UP",
                "cases", "UP",
                "models", "UP"
        ));
        return health;
    }

    @Override
    public Map<String, String> status() {
        return Map.of(
                "gateway", "ACTIVE",
                "version", "1.0.0",
                "timestamp", java.time.Instant.now().toString()
        );
    }
}
