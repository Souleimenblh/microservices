package com.awd.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Circuit Breaker route configuration for Candidat service.
 * Active only when profile 'circuitbreaker' is enabled.
 */
@Configuration
@Profile("circuitbreaker")
public class GatewayCircuitBreakerRoutesConfig {

    @Bean
    public RouteLocator circuitBreakerRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("candidat-circuitbreaker-route", r -> r
                        .order(-1) // Evaluated before standard routes
                        .path("/candidat/**")
                        .filters(f -> f
                                .rewritePath("/candidat/?(?<segment>.*)", "/api/candidates/${segment}")
                                .circuitBreaker(c -> c
                                        .setName("candidatCB")
                                        .setFallbackUri("forward:/fallback/candidat")
                                )
                        )
                        .uri("lb://candidat"))
                .build();
    }
}
