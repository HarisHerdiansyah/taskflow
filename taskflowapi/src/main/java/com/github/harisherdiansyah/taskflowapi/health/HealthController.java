package com.github.harisherdiansyah.taskflowapi.health;

import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes a lightweight health endpoint for smoke checks and OpenAPI verification.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    public record HealthResponse(@NotNull String status) {}

    @GetMapping
    public HealthResponse health() {
        return new HealthResponse("UP");
    }
}

