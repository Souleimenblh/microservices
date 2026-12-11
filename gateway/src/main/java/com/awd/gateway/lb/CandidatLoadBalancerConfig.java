package com.awd.gateway.lb;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Custom LoadBalancer configuration for the Candidat service.
 * <p>
 * IMPORTANT: This configuration class must NOT be annotated with @Configuration
 * and must NOT be scanned by Spring's component scanning.
 * Otherwise, Spring Cloud LoadBalancer would apply this configuration globally
 * to all services (such as 'job'), making them also use RandomLoadBalancer
 * instead of the default Round Robin algorithm.
 */
public class CandidatLoadBalancerConfig {

    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(
            Environment environment,
            LoadBalancerClientFactory loadBalancerClientFactory) {
        String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(
                loadBalancerClientFactory.getLazyProvider(name, ServiceInstanceListSupplier.class),
                name
        );
    }
}
