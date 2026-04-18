package com.aegis.platform.common.security;

import com.aegis.platform.common.crypto.AegisEncryptionProperties;
import com.aegis.platform.common.crypto.DataEncryptionService;
import com.aegis.platform.common.crypto.DefaultDataEncryptionService;
import com.aegis.platform.common.secrets.AegisSecretsProperties;
import com.aegis.platform.common.secrets.DefaultSecretResolver;
import com.aegis.platform.common.secrets.SecretResolver;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;

@Configuration
@EnableConfigurationProperties({
        AegisSecurityProperties.class,
        AegisTlsProperties.class,
        AegisSecretsProperties.class,
        AegisEncryptionProperties.class
})
public class AegisPlatformSecurityConfiguration {

    @Bean
    SecretResolver secretResolver(AegisSecretsProperties properties) {
        return new DefaultSecretResolver(properties);
    }

    @Bean
    DataEncryptionService dataEncryptionService(AegisEncryptionProperties properties, SecretResolver secretResolver) {
        return new DefaultDataEncryptionService(properties, secretResolver);
    }

    @Bean
    HttpClient aegisServiceHttpClient(AegisTlsProperties properties, SecretResolver secretResolver) {
        return MutualTlsHttpClientFactory.create(properties, secretResolver);
    }
}
