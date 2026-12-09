package com.smartbusiness.shared.interfaces.rest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Public liveness probe containing no account or infrastructure details. */
@RestController
public class HealthController {
    @GetMapping("/api/auth/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
