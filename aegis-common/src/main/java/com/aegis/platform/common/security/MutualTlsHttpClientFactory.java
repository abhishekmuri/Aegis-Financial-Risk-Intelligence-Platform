package com.aegis.platform.common.security;

import com.aegis.platform.common.secrets.SecretResolver;
import org.springframework.util.StringUtils;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;

public final class MutualTlsHttpClientFactory {

    private MutualTlsHttpClientFactory() {
    }

    public static HttpClient create(AegisTlsProperties properties, SecretResolver secretResolver) {
        HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(properties.getConnectTimeout());
        if (!properties.isEnabled()) {
            return builder.build();
        }
        builder.sslContext(buildSslContext(properties, secretResolver));
        return builder.build();
    }

    private static SSLContext buildSslContext(AegisTlsProperties properties, SecretResolver secretResolver) {
        try {
            KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagerFactory.init(loadStore(
                            properties.getKeyStorePath(),
                            properties.getKeyStoreType(),
                            secretResolver.resolveRequired(properties.getKeyStorePasswordRef()).toCharArray()),
                    secretResolver.resolveRequired(properties.getKeyStorePasswordRef()).toCharArray());

            TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            if (StringUtils.hasText(properties.getTrustStorePath())) {
                trustManagerFactory.init(loadStore(
                        properties.getTrustStorePath(),
                        properties.getTrustStoreType(),
                        secretResolver.resolveRequired(properties.getTrustStorePasswordRef()).toCharArray()));
            } else {
                trustManagerFactory.init((KeyStore) null);
            }

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(keyManagerFactory.getKeyManagers(), trustManagerFactory.getTrustManagers(), null);
            return sslContext;
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to initialize mTLS HTTP client", ex);
        }
    }

    private static KeyStore loadStore(String location, String type, char[] password) throws Exception {
        if (!StringUtils.hasText(location)) {
            throw new IllegalStateException("TLS keystore location is required when mTLS is enabled");
        }
        KeyStore keyStore = KeyStore.getInstance(type);
        try (InputStream inputStream = Files.newInputStream(Path.of(location))) {
            keyStore.load(inputStream, password);
        }
        return keyStore;
    }
}
