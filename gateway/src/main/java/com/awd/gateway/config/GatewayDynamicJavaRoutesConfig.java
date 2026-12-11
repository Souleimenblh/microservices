package com.awd.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Dynamic Java routing definition with Eureka load balancing.
 * Active when profile 'dynamic-java' is enabled.
 */
@Configuration
@Profile("dynamic-java")
public class GatewayDynamicJavaRoutesConfig {

    @Bean
    public RouteLocator dynamicJavaRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // Dedicated OpenAPI doc routes before generic path rewrites
                .route("dynamic-java-candidat-api-docs", r -> r
                        .order(1)
                        .path("/candidat/v3/api-docs")
                        .filters(f -> f.setPath("/v3/api-docs"))
                        .uri("lb://candidat"))
                .route("dynamic-java-job-api-docs", r -> r
                        .order(1)
                        .path("/jobs/v3/api-docs")
                        .filters(f -> f.setPath("/v3/api-docs"))
                        .uri("lb://job"))
                // Exact root routes
                .route("dynamic-java-candidat-service-exact", r -> r
                        .order(2)
                        .path("/candidat")
                        .filters(f -> f.setPath("/api/candidates"))
                        .uri("lb://candidat"))
                .route("dynamic-java-job-service-exact", r -> r
                        .order(2)
                        .path("/jobs")
                        .filters(f -> f.setPath("/api/jobs"))
                        .uri("lb://job"))
                // Generic business routes with path rewriting
                .route("dynamic-java-candidat-service", r -> r
                        .order(3)
                        .path("/candidat/**")
                        .filters(f -> f.rewritePath("/candidat/(?<segment>.*)", "/api/candidates/${segment}"))
                        .uri("lb://candidat"))
                .route("dynamic-java-job-service", r -> r
                        .order(3)
                        .path("/jobs/**")
                        .filters(f -> f.rewritePath("/jobs/(?<segment>.*)", "/api/jobs/${segment}"))
                        .uri("lb://job"))
                .build();
    }
}
