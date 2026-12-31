package com.example.enterprise_ai_backend.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Custom Spring Boot Actuator HealthIndicator that checks the FastAPI ML microservice.
 */
@Component("mlService")
public class MlServiceHealthIndicator implements HealthIndicator {

    private final RestClient restClient;
    private final String mlBaseUrl;

    public MlServiceHealthIndicator(@Value("${app.ml.base-url:http://localhost:8000}") String mlBaseUrl) {
        this.mlBaseUrl = mlBaseUrl;
        this.restClient = RestClient.builder().baseUrl(mlBaseUrl).build();
    }

    @Override
    public Health health() {
        try {
            restClient.get()
                    .uri("/openapi.json")
                    .retrieve()
                    .toBodilessEntity();
            return Health.up()
                    .withDetail("url", mlBaseUrl)
                    .withDetail("status", "Reachable")
                    .build();
        } catch (Exception ex) {
            return Health.down()
                    .withDetail("url", mlBaseUrl)
                    .withDetail("status", "Offline (fallback active)")
                    .withDetail("error", ex.getClass().getSimpleName())
                    .build();
        }
    }
}
