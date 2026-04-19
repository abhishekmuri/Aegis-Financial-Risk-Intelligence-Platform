package com.aegis.platform.common.persistence;

import com.aegis.platform.common.adapters.out.persistence.AegisEntities;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@ConditionalOnProperty(prefix = "aegis.persistence", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(AegisPersistenceProperties.class)
@EnableJpaRepositories(basePackageClasses = DecisionJpaRepository.class)
@EntityScan(basePackageClasses = AegisEntities.TransactionEntity.class)
public class AegisPersistenceConfiguration {
}
