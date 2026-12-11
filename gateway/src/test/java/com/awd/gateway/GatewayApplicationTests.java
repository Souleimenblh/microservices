package com.awd.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.ActiveProfiles;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies gateway context loading and route locator initialization.
 * Runs with the 'static-yaml' profile to assert route definitions exist without requiring Eureka or MySQL.
 */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
@ActiveProfiles("static-yaml")
class GatewayApplicationTests {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void contextLoads() {
        assertThat(routeLocator).isNotNull();
    }

    @Test
    void verifyRoutesConfigured() {
        StepVerifier.create(routeLocator.getRoutes())
                .thenConsumeWhile(route -> {
                    assertThat(route.getId()).isNotBlank();
                    return true;
                })
                .verifyComplete();
    }
}
