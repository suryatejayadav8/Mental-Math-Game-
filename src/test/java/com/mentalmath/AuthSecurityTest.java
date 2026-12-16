package com.mentalmath;

import com.mentalmath.controller.HealthController;
import com.mentalmath.db.DatabaseConnection;
import com.mentalmath.manager.PlayerManager;
import com.mentalmath.manager.ScoreManager;
import com.mentalmath.model.Player;
import com.mentalmath.model.Score;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.http.ResponseEntity;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class AuthSecurityTest {

    @BeforeClass
    public static void checkDbAvailable() {
        boolean connected = DatabaseConnection.testConnection();
        Assume.assumeTrue("MySQL database mental_math_game is reachable", connected);
    }

    @Test
    public void testBackendHealthCheck() {
        HealthController controller = new HealthController();
        ResponseEntity<Map<String, Object>> response = controller.checkHealth();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals("UP", body.get("status"));
        assertEquals("CONNECTED", body.get("database"));
        assertEquals("mental_math_game", body.get("databaseName"));
    }

    @Test
    public void testRegistrationLoginAndSecurityCycle() throws Exception {
        PlayerManager playerManager = new PlayerManager();
        ScoreManager scoreManager = new ScoreManager();

        String testUsername = "SecUser_" + System.currentTimeMillis() % 1000000;
        String validPassword = "CorrectPassword123";
        String wrongPassword = "WrongPassword999";

        // 1. New user registration with password
        Player registered = playerManager.registerPlayer(testUsername, validPassword);
        assertNotNull("Registration with valid password should succeed", registered);
        assertTrue("Generated ID should be positive", registered.getPlayerId() > 0);

        // Verify password hash in database starts with BCrypt prefix ($2a$ or $2b$)
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT password_hash FROM players WHERE player_id = ?")) {
            stmt.setInt(1, registered.getPlayerId());
            try (ResultSet rs = stmt.executeQuery()) {
                assertTrue("Player record must exist in MySQL", rs.next());
                String hash = rs.getString("password_hash");
                assertNotNull("BCrypt hash must be stored in database", hash);
                assertTrue("Hash must be a valid BCrypt string", hash.startsWith("$2a$") || hash.startsWith("$2b$"));
                assertNotEquals("Plaintext password must NEVER be stored in database", validPassword, hash);
            }
        }

        // 2. Duplicate username registration handling
        Player duplicate = playerManager.registerPlayer(testUsername, "AnotherPassword");
        assertNull("Duplicate username registration must fail", duplicate);
        assertNotNull("Error message should be set for duplicate username", playerManager.getLastErrorMessage());
        assertTrue("Error should mention already taken", playerManager.getLastErrorMessage().contains("already taken"));

        // 3. Invalid password handling
        Player failedLogin = playerManager.loginPlayer(testUsername, wrongPassword);
        assertNull("Login with wrong password must fail", failedLogin);
        assertEquals("Invalid password. Please check your credentials.", playerManager.getLastErrorMessage());

        // 4. Existing user valid login
        Player successfulLogin = playerManager.loginPlayer(testUsername, validPassword);
        assertNotNull("Login with correct password must succeed", successfulLogin);
        assertEquals(registered.getPlayerId(), successfulLogin.getPlayerId());
        assertEquals(testUsername, successfulLogin.getPlayerName());

        // 5. Score submission
        Score score = new Score(successfulLogin.getPlayerId(), "MEDIUM", 10, 8, 80, 45);
        boolean scoreSaved = scoreManager.saveScore(score);
        assertTrue("Score submission must succeed", scoreSaved);

        // 6. Score history retrieval
        List<Score> history = scoreManager.getPlayerScores(successfulLogin.getPlayerId());
        assertNotNull("History should be returned", history);
        assertFalse("History should not be empty", history.isEmpty());
        assertEquals(80, history.get(0).getScore());

        // 7. Leaderboard retrieval
        List<Score> leaderboard = scoreManager.getTopScores(10);
        assertNotNull("Leaderboard should be returned", leaderboard);
        assertFalse("Leaderboard should contain records", leaderboard.isEmpty());
    }
}
