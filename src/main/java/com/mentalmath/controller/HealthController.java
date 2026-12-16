package com.mentalmath.controller;

import com.mentalmath.db.DatabaseConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Health check endpoint reporting API status and database connectivity.
 * Safe for public pinging without exposing database credentials.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> checkHealth() {
        Map<String, Object> health = new LinkedHashMap<>();
        boolean dbConnected = DatabaseConnection.checkConnection();
        if (dbConnected) {
            com.mentalmath.manager.PlayerManager.ensurePasswordColumnExists();
        }

        health.put("status", dbConnected ? "UP" : "DEGRADED");
        health.put("backend", "Mental Math Game REST API");
        health.put("database", dbConnected ? "CONNECTED" : "DISCONNECTED");
        health.put("databaseName", "mental_math_game");
        health.put("timestamp", System.currentTimeMillis());

        HttpStatus httpStatus = dbConnected ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(httpStatus).body(health);
    }
}
