package com.aegis.platform.common.secrets;

import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class DefaultSecretResolver implements SecretResolver {

    private final AegisSecretsProperties properties;
    private final Map<String, CachedSecret> cache = new ConcurrentHashMap<>();

    public DefaultSecretResolver(AegisSecretsProperties properties) {
        this.properties = properties;
    }

    @Override
    public Optional<String> resolve(String reference) {
        if (!StringUtils.hasText(reference)) {
            return Optional.empty();
        }
        CachedSecret cached = cache.get(reference);
        if (cached != null && cached.validUntil().isAfter(Instant.now())) {
            return Optional.of(cached.value());
        }
        Optional<String> resolved = resolveUncached(reference);
        resolved.ifPresent(value -> cache.put(reference, new CachedSecret(value, Instant.now().plus(properties.getCacheTtl()))));
        return resolved;
    }

    private Optional<String> resolveUncached(String reference) {
        if (reference.startsWith("literal:")) {
            return Optional.of(reference.substring("literal:".length()));
        }
        if (reference.startsWith("env:")) {
            return environment(reference.substring("env:".length()));
        }
        if (reference.startsWith("file:")) {
            return file(Path.of(reference.substring("file:".length())));
        }
        if (reference.startsWith("vault:")) {
            return vault(reference.substring("vault:".length()));
        }
        if (reference.startsWith("aws-sm:")) {
            return awsSecretsManager(reference.substring("aws-sm:".length()));
        }
        return environment(reference);
    }

    private Optional<String> environment(String name) {
        String normalized = normalizeName(name);
        String envValue = System.getenv(normalized);
        if (StringUtils.hasText(envValue)) {
            return Optional.of(envValue.trim());
        }
        String propertyValue = System.getProperty(normalized);
        if (StringUtils.hasText(propertyValue)) {
            return Optional.of(propertyValue.trim());
        }
        return Optional.empty();
    }

    private Optional<String> file(Path path) {
        try {
            if (Files.exists(path)) {
                return Optional.of(Files.readString(path).trim());
            }
            return Optional.empty();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read secret file " + path, ex);
        }
    }

    private Optional<String> vault(String reference) {
        String envName = "VAULT_" + normalizeName(reference.replace('#', '_'));
        Optional<String> fromEnv = environment(envName);
        if (fromEnv.isPresent()) {
            return fromEnv;
        }
        String[] parts = reference.split("#", 2);
        String path = parts[0];
        String key = parts.length > 1 ? parts[1] : "value";
        return file(Path.of(properties.getMountedBasePath(), "vault", path, key));
    }

    private Optional<String> awsSecretsManager(String reference) {
        String envName = "AWS_SM_" + normalizeName(reference);
        Optional<String> fromEnv = environment(envName);
        if (fromEnv.isPresent()) {
            return fromEnv;
        }
        return file(Path.of(properties.getMountedBasePath(), "aws-secrets-manager", reference));
    }

    private String normalizeName(String value) {
        return value.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
    }

    private record CachedSecret(String value, Instant validUntil) {
    }
}
