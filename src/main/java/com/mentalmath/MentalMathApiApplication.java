package com.mentalmath;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

/**
 * Entry point for the Mental Math Game Spring Boot REST API.
 * Reuses existing JDBC and Game Engine business logic.
 */
@SpringBootApplication
public class MentalMathApiApplication {

    @Value("${app.cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173,http://localhost:3000,https://mental-math-game-psi.vercel.app}")
    private String allowedOrigins;

    public static void main(String[] args) {
        SpringApplication.run(MentalMathApiApplication.class, args);
    }

    /**
     * Configures explicit CORS mappings for local development and Vercel production:
     * - Reads allowed origins from CORS_ALLOWED_ORIGINS environment variable
     * - Allows Vercel preview deployments for this app via origin pattern
     * - Does not use wildcard '*' or enable credentials unnecessarily (auth uses JSON + localStorage)
     */
    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                String[] origins = Arrays.stream(allowedOrigins.split(","))
                        .map(String::trim)
                        .filter(origin -> !origin.isEmpty())
                        .toArray(String[]::new);

                String[] patterns = new String[origins.length + 1];
                System.arraycopy(origins, 0, patterns, 0, origins.length);
                patterns[origins.length] = "https://mental-math-game-*.vercel.app";

                registry.addMapping("/api/**")
                        .allowedOriginPatterns(patterns)
                        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                        .allowedHeaders("Content-Type", "Authorization", "Accept", "X-Requested-With", "Origin")
                        .allowCredentials(false)
                        .maxAge(3600);
            }
        };
    }
}
