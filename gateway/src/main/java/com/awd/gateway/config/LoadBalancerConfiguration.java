package com.awd.gateway.config;

import com.awd.gateway.lb.CandidatLoadBalancerConfig;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import org.springframework.context.annotation.Configuration;

/**
 * Applies custom LoadBalancer configuration specifically to the candidat service (and fallback alias awd-monolith).
 * Keeping this annotation on a separate configuration class prevents CandidatLoadBalancerConfig
 * from being component-scanned into the global Spring application context.
 */
@Configuration
@LoadBalancerClients({
        @LoadBalancerClient(name = "candidat", configuration = CandidatLoadBalancerConfig.class),
        @LoadBalancerClient(name = "awd-monolith", configuration = CandidatLoadBalancerConfig.class)
})
public class LoadBalancerConfiguration {
}
