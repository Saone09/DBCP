package com.banking.config;

import org.keycloak.adapters.springboot.KeycloakSpringBootProperties;
import org.keycloak.adapters.springsecurity.KeycloakConfiguration;
import org.keycloak.adapters.springsecurity.filter.KeycloakAuthenticationProcessingFilter;
import org.keycloak.adapters.springsecurity.handler.KeycloakLogoutSuccessHandler;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@KeycloakConfiguration
@EnableWebSecurity
public class KeycloakConfig extends KeycloakConfiguration {

    private final KeycloakSpringBootProperties keycloakSpringBootProperties;

    public KeycloakConfig(KeycloakSpringBootProperties keycloakSpringBootProperties) {
        this.keycloakSpringBootProperties = keycloakSpringBootProperties;
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        super.configure(http);

        http
            .authorizeRequests(authz -> authz
                .antMatchers("/api/customers/**", "/api/transfers/**", "/api/health/**", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .anyRequest().authenticated()
            )
            .csrf(csrf -> csrf.disable())
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt)));
    }
}