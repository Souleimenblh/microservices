package com.awd.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Static Java routing definition.
 * Active only when profile 'static-java' is enabled.
 * Points to fixed host/port (http://localhost:8081 for candidat, http://localhost:8082 for job).
 */
@Configuration
@Profile("static-java")
public class GatewayStaticJavaRoutesConfig {

    @Bean
    public RouteLocator staticJavaRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // Dedicated OpenAPI doc routes before generic path rewrites
                .route("static-candidat-api-docs", r -> r
                        .order(1)
                        .path("/candidat/v3/api-docs")
                        .filters(f -> f.setPath("/v3/api-docs"))
                        .uri("http://localhost:8081"))
                .route("static-job-api-docs", r -> r
                        .order(1)
                        .path("/jobs/v3/api-docs")
                        .filters(f -> f.setPath("/v3/api-docs"))
                        .uri("http://localhost:8082"))
                // Exact root routes
                .route("static-candidat-service-exact", r -> r
                        .order(2)
                        .path("/candidat")
                        .filters(f -> f.setPath("/api/candidates"))
                        .uri("http://localhost:8081"))
                .route("static-job-service-exact", r -> r
                        .order(2)
                        .path("/jobs")
                        .filters(f -> f.setPath("/api/jobs"))
                        .uri("http://localhost:8082"))
                // Generic business routes with path rewriting
                .route("static-candidat-service", r -> r
                        .order(3)
                        .path("/candidat/**")
                        .filters(f -> f.rewritePath("/candidat/(?<segment>.*)", "/api/candidates/${segment}"))
                        .uri("http://localhost:8081"))
                .route("static-job-service", r -> r
                        .order(3)
                        .path("/jobs/**")
                        .filters(f -> f.rewritePath("/jobs/(?<segment>.*)", "/api/jobs/${segment}"))
                        .uri("http://localhost:8082"))
                .build();
    }
}
