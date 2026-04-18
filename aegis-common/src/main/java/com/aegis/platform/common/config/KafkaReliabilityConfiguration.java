package com.aegis.platform.common.config;

import com.aegis.platform.common.messaging.CorrelationHeaders;
import com.aegis.platform.common.messaging.CorrelationIdHolder;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaRetryTopic;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.RecordInterceptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.util.backoff.FixedBackOff;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Configuration
@EnableKafkaRetryTopic
public class KafkaReliabilityConfiguration {

    @Bean
    public CommonErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);
        return new DefaultErrorHandler(recoverer, new FixedBackOff(1_000L, 2L));
    }

    @Bean
    public RecordInterceptor<String, Object> correlationRecordInterceptor() {
        return (record, partition) -> {
            ensureHeader(record, CorrelationHeaders.CORRELATION_ID);
            ensureHeader(record, CorrelationHeaders.IDEMPOTENCY_KEY);
            String correlationId = headerValue(record, CorrelationHeaders.CORRELATION_ID);
            CorrelationIdHolder.set(correlationId);
            return record;
        };
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory(
            ConsumerFactory<String, Object> consumerFactory,
            CommonErrorHandler kafkaErrorHandler,
            RecordInterceptor<String, Object> correlationRecordInterceptor
    ) {
        ConcurrentKafkaListenerContainerFactory<String, Object> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        factory.setRecordInterceptor(correlationRecordInterceptor);
        return factory;
    }

    @Bean
    public TaskScheduler kafkaRetryTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("aegis-kafka-retry-");
        scheduler.setDaemon(true);
        scheduler.initialize();
        return scheduler;
    }


    private void ensureHeader(ConsumerRecord<String, Object> record, String headerName) {
        if (record.headers().lastHeader(headerName) == null) {
            record.headers().add(headerName, UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    private String headerValue(ConsumerRecord<String, Object> record, String headerName) {
        Header header = record.headers().lastHeader(headerName);
        if (header == null) {
            return UUID.randomUUID().toString();
        }
        return new String(header.value(), StandardCharsets.UTF_8);
    }
}
