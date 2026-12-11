package com.awd.gateway.fallback;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Reactive Fallback Controller invoked when the CircuitBreaker opens or times out for Candidat service.
 * Active under the 'circuitbreaker' Spring profile.
 */
@RestController
@RequestMapping("/fallback")
@Profile("circuitbreaker")
public class FallbackController {

    @GetMapping("/candidat")
    public Mono<ResponseEntity<Map<String, Object>>> candidatFallback() {
        Map<String, Object> response = Map.of(
                "message", "Service Candidat temporairement indisponible",
                "degraded", true
        );
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response));
    }
}
