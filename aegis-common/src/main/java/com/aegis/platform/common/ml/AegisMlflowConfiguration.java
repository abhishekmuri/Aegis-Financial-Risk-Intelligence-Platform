package com.aegis.platform.common.ml;

import com.aegis.platform.common.secrets.SecretResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;

@Configuration
@EnableConfigurationProperties(AegisMlflowProperties.class)
public class AegisMlflowConfiguration {

    @Bean
    MlflowClient mlflowClient(
            AegisMlflowProperties properties,
            HttpClient httpClient,
            ObjectMapper objectMapper,
            SecretResolver secretResolver
    ) {
        if (!properties.isEnabled()) {
            return new NoOpMlflowClient();
        }
        return new HttpMlflowClient(httpClient, objectMapper, properties, secretResolver);
    }
}
