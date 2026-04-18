package com.aegis.platform.common.runtime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
public class ServiceStartupLogger {

    private static final Logger log = LoggerFactory.getLogger(ServiceStartupLogger.class);

    private final Environment environment;

    public ServiceStartupLogger(Environment environment) {
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady(ApplicationReadyEvent event) {
        String serviceName = environment.getProperty("spring.application.name", "aegis-service");
        String host = environment.getProperty("aegis.runtime.host", "localhost");
        String scheme = Boolean.parseBoolean(environment.getProperty("server.ssl.enabled", "false")) ? "https" : "http";
        String contextPath = normalizeContextPath(environment.getProperty("server.servlet.context-path", ""));
        String port = resolvePort(event.getApplicationContext());
        String baseUrl = scheme + "://" + host + ":" + port + contextPath;
        String actuatorUrl = baseUrl + "/actuator";
        String healthUrl = actuatorUrl + "/health";
        String kafkaBootstrap = environment.getProperty("spring.kafka.bootstrap-servers", "not-configured");
        String profiles = activeProfiles();

        log.info("""

                ===========================================================================
                AEGIS SERVICE READY
                Service      : {}
                Port         : {}
                Base URL     : {}
                Actuator     : {}
                Health       : {}
                Kafka        : {}
                Profiles     : {}
                ===========================================================================
                """,
                serviceName,
                port,
                baseUrl,
                actuatorUrl,
                healthUrl,
                kafkaBootstrap,
                profiles
        );
    }

    private String resolvePort(ApplicationContext applicationContext) {
        if (applicationContext instanceof WebServerApplicationContext webServerApplicationContext
                && webServerApplicationContext.getWebServer() != null) {
            return String.valueOf(webServerApplicationContext.getWebServer().getPort());
        }
        return environment.getProperty("local.server.port", environment.getProperty("server.port", "unknown"));
    }

    private String activeProfiles() {
        String[] activeProfiles = environment.getActiveProfiles();
        return activeProfiles.length == 0 ? "default" : Arrays.toString(activeProfiles);
    }

    private String normalizeContextPath(String contextPath) {
        if (contextPath == null || contextPath.isBlank() || "/".equals(contextPath)) {
            return "";
        }
        return contextPath.startsWith("/") ? contextPath : "/" + contextPath;
    }
}
