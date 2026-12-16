package com.mentalmath.controller;

import com.mentalmath.dto.AuthRequest;
import com.mentalmath.dto.AuthResponse;
import com.mentalmath.manager.PlayerManager;
import com.mentalmath.model.Player;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller handling player registration, login, and profile retrieval.
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final PlayerManager playerManager = new PlayerManager();

    @PostMapping("/auth/register")
    public ResponseEntity<AuthResponse> register(@RequestBody AuthRequest request) {
        if (request == null || request.getPlayerName() == null || request.getPlayerName().trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(new AuthResponse(false, "Player name cannot be empty.", null));
        }

        String sanitized = PlayerManager.sanitizeName(request.getPlayerName());
        if (sanitized == null) {
            return ResponseEntity.badRequest()
                    .body(new AuthResponse(false, "Invalid player name. Must be 2-50 characters (letters, numbers, spaces, underscores).", null));
        }

        Player player = playerManager.registerPlayer(sanitized, request.getPassword());
        if (player != null) {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new AuthResponse(true, "Registration successful! Welcome, " + player.getPlayerName(), player));
        }

        String err = playerManager.getLastErrorMessage();
        HttpStatus status = HttpStatus.BAD_REQUEST;
        if (err != null && (err.contains("already taken") || err.toLowerCase().contains("duplicate"))) {
            status = HttpStatus.CONFLICT;
        }

        return ResponseEntity.status(status)
                .body(new AuthResponse(false, err != null ? err : "Registration failed.", null));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<AuthResponse> login(@RequestBody AuthRequest request) {
        if (request == null || request.getPlayerName() == null || request.getPlayerName().trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(new AuthResponse(false, "Player name is required.", null));
        }

        String sanitized = PlayerManager.sanitizeName(request.getPlayerName());
        if (sanitized == null) {
            return ResponseEntity.badRequest()
                    .body(new AuthResponse(false, "Invalid player name format.", null));
        }

        Player player = playerManager.loginPlayer(sanitized, request.getPassword());
        if (player != null) {
            return ResponseEntity.ok(new AuthResponse(true, "Login successful! Welcome back, " + player.getPlayerName(), player));
        }

        String err = playerManager.getLastErrorMessage();
        HttpStatus status = HttpStatus.UNAUTHORIZED;
        if (err != null && err.contains("not found")) {
            status = HttpStatus.NOT_FOUND;
        }

        return ResponseEntity.status(status)
                .body(new AuthResponse(false, err != null ? err : "Authentication failed.", null));
    }

    @GetMapping("/players/{playerId}")
    public ResponseEntity<?> getPlayer(@PathVariable("playerId") int playerId) {
        Player player = playerManager.getPlayerById(playerId);
        if (player != null) {
            return ResponseEntity.ok(player);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new AuthResponse(false, "Player with ID " + playerId + " not found.", null));
    }
}
