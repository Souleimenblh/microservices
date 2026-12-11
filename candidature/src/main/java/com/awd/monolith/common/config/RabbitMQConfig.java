package com.awd.monolith.common.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String JOB_QUEUE = "jobQueue";

    @Bean
    public Queue jobQueue() {
        // File d'attente durable pour les notifications d'offres d'emploi
        return new Queue(JOB_QUEUE, true);
    }
}
