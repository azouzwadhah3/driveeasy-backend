package com.driveeasy.location;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Point d'entrée du microservice location-service.
 */
@SpringBootApplication
public class LocationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(LocationServiceApplication.class, args);
    }

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder(ObservationRegistry observationRegistry) {
        // JdkClientHttpRequestFactory supporte PATCH nativement
        return RestClient.builder()
                .observationRegistry(observationRegistry)
                .requestFactory(new JdkClientHttpRequestFactory());
    }
}
