package com.aegis.platform.common.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableMethodSecurity
public class AegisWebSecurityConfiguration {

    @Bean
    SecurityFilterChain aegisSecurityFilterChain(
            HttpSecurity http,
            AegisSecurityProperties securityProperties,
            MutualTlsAuthenticationFilter mutualTlsAuthenticationFilter,
            OAuth2JwtAuthenticationFilter oauth2JwtAuthenticationFilter
    ) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(registry -> {
                    securityProperties.getPublicPaths().forEach(path -> registry.requestMatchers(path, path + "/**").permitAll());
                    if (!securityProperties.isEnabled()) {
                        registry.anyRequest().permitAll();
                    } else {
                        registry.anyRequest().authenticated();
                    }
                })
                .addFilterBefore(mutualTlsAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(oauth2JwtAuthenticationFilter, MutualTlsAuthenticationFilter.class)
                .anonymous(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    UserDetailsService aegisExternalOnlyUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("Aegis uses external OAuth2/JWT or mTLS authentication only");
        };
    }
}
