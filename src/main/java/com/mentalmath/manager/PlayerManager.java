package com.mentalmath.manager;

import com.mentalmath.db.DatabaseConnection;
import com.mentalmath.model.Player;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;

/**
 * Handles database operations for players (Registration, Login, Verification).
 * All queries utilize PreparedStatements to prevent SQL injection.
 * Implements BCrypt password hashing for secure authentication.
 */
public class PlayerManager {

    private static final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private static volatile boolean columnChecked = false;
    private String lastErrorMessage = null;

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    /**
     * Ensures the players and scores tables and password_hash column exist
     * without modifying existing table definitions, rows, or primary keys.
     */
    public static synchronized void ensurePasswordColumnExists() {
        if (columnChecked) {
            return;
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS players (" +
                        "player_id INT NOT NULL AUTO_INCREMENT, " +
                        "player_name VARCHAR(100) NOT NULL, " +
                        "created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP, " +
                        "password_hash VARCHAR(255) NULL, " +
                        "PRIMARY KEY (player_id), " +
                        "UNIQUE KEY player_name (player_name)" +
                        ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci"
                );
                stmt.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS scores (" +
                        "score_id INT NOT NULL AUTO_INCREMENT, " +
                        "player_id INT NOT NULL, " +
                        "difficulty VARCHAR(20) NOT NULL, " +
                        "total_questions INT NOT NULL, " +
                        "correct_answers INT NOT NULL, " +
                        "score INT NOT NULL, " +
                        "time_taken INT NULL, " +
                        "played_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP, " +
                        "PRIMARY KEY (score_id), " +
                        "KEY player_id (player_id), " +
                        "CONSTRAINT scores_ibfk_1 FOREIGN KEY (player_id) REFERENCES players (player_id)" +
                        ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci"
                );
            }

            DatabaseMetaData meta = conn.getMetaData();
            boolean hasCol = false;
            try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, "players", "password_hash")) {
                if (rs.next()) {
                    hasCol = true;
                }
            }
            if (!hasCol) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.executeUpdate("ALTER TABLE players ADD COLUMN password_hash VARCHAR(255) NULL");
                    System.out.println("✅ Added BCrypt password_hash column to players table.");
                }
            }
            columnChecked = true;
        } catch (SQLException e) {
            System.err.println("⚠️ Schema initialization warning: " + e.getMessage());
        }
    }

    /**
     * Registers a new player with an optional password.
     *
     * @param rawName     Desired player name
     * @param rawPassword Desired password (optional or min 6 chars)
     * @return Newly created Player object, or null if registration failed
     */
    public Player registerPlayer(String rawName, String rawPassword) {
        lastErrorMessage = null;
        ensurePasswordColumnExists();

        String playerName = sanitizeName(rawName);
        if (playerName == null) {
            lastErrorMessage = "Invalid player name. Name must be 2-50 characters (letters, numbers, spaces, underscores).";
            System.out.println("❌ " + lastErrorMessage);
            return null;
        }

        if (playerExists(playerName)) {
            lastErrorMessage = "Player name '" + playerName + "' is already taken! Please choose another name or login.";
            System.out.println("⚠️ " + lastErrorMessage);
            return null;
        }

        if (rawPassword != null && !rawPassword.trim().isEmpty() && rawPassword.trim().length() < 6) {
            lastErrorMessage = "Password must be at least 6 characters long.";
            System.out.println("❌ " + lastErrorMessage);
            return null;
        }

        String passwordHash = (rawPassword != null && !rawPassword.trim().isEmpty())
                ? passwordEncoder.encode(rawPassword.trim())
                : null;

        String sqlWithPass = "INSERT INTO players (player_name, password_hash) VALUES (?, ?)";
        String sqlNoPass = "INSERT INTO players (player_name) VALUES (?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean usePass = (passwordHash != null);
            String sql = usePass ? sqlWithPass : sqlNoPass;

            try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setString(1, playerName);
                if (usePass) {
                    stmt.setString(2, passwordHash);
                }

                int affectedRows = stmt.executeUpdate();
                if (affectedRows > 0) {
                    try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                        if (generatedKeys.next()) {
                            int playerId = generatedKeys.getInt(1);
                            Timestamp now = new Timestamp(System.currentTimeMillis());
                            System.out.println("✅ Registration successful! Welcome, " + playerName + " (ID: " + playerId + ").");
                            return new Player(playerId, playerName, now);
                        }
                    }
                }
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062 || (e.getMessage() != null && e.getMessage().toLowerCase().contains("duplicate"))) {
                lastErrorMessage = "Player name '" + playerName + "' is already taken! Please choose another name or login.";
                System.out.println("⚠️ " + lastErrorMessage);
            } else {
                lastErrorMessage = "Database error during registration: " + e.getMessage();
                System.err.println("❌ " + lastErrorMessage);
            }
        }
        return null;
    }

    /**
     * Backward-compatible registration without password.
     */
    public Player registerPlayer(String rawName) {
        return registerPlayer(rawName, null);
    }

    /**
     * Authenticates an existing player by name and password.
     *
     * @param rawName     Player name
     * @param rawPassword Player password (optional for legacy accounts)
     * @return Player object if found and verified, or null
     */
    public Player loginPlayer(String rawName, String rawPassword) {
        lastErrorMessage = null;
        ensurePasswordColumnExists();

        String playerName = sanitizeName(rawName);
        if (playerName == null) {
            lastErrorMessage = "Invalid player name. Please enter a valid name (2-50 characters).";
            System.out.println("❌ " + lastErrorMessage);
            return null;
        }

        String sql = "SELECT player_id, player_name, created_at, password_hash FROM players WHERE player_name = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, playerName);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    int playerId = rs.getInt("player_id");
                    String name = rs.getString("player_name");
                    Timestamp createdAt = rs.getTimestamp("created_at");
                    String storedHash = rs.getString("password_hash");

                    // Password validation:
                    if (storedHash != null && !storedHash.trim().isEmpty()) {
                        if (rawPassword == null || rawPassword.trim().isEmpty() ||
                                !passwordEncoder.matches(rawPassword.trim(), storedHash)) {
                            lastErrorMessage = "Invalid password. Please check your credentials.";
                            System.out.println("❌ " + lastErrorMessage);
                            return null;
                        }
                    } else if (rawPassword != null && !rawPassword.trim().isEmpty()) {
                        // Upgrade legacy account with BCrypt password hash on first password login
                        try (PreparedStatement updateStmt = conn.prepareStatement("UPDATE players SET password_hash = ? WHERE player_id = ?")) {
                            updateStmt.setString(1, passwordEncoder.encode(rawPassword.trim()));
                            updateStmt.setInt(2, playerId);
                            updateStmt.executeUpdate();
                            System.out.println("🔐 Secured player '" + name + "' with BCrypt password.");
                        } catch (SQLException ignore) {
                            // Non-fatal if update fails
                        }
                    }

                    System.out.println("✅ Login successful! Welcome back, " + name + "!");
                    return new Player(playerId, name, createdAt);
                } else {
                    lastErrorMessage = "Player '" + playerName + "' not found. Please register first!";
                    System.out.println("⚠️ " + lastErrorMessage);
                }
            }
        } catch (SQLException e) {
            lastErrorMessage = "Database error during login: " + e.getMessage();
            System.err.println("❌ " + lastErrorMessage);
        }
        return null;
    }

    /**
     * Backward-compatible login without password.
     */
    public Player loginPlayer(String rawName) {
        return loginPlayer(rawName, null);
    }

    /**
     * Retrieves a player by their ID.
     */
    public Player getPlayerById(int playerId) {
        String sql = "SELECT player_id, player_name, created_at FROM players WHERE player_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, playerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("player_id");
                    String name = rs.getString("player_name");
                    Timestamp createdAt = rs.getTimestamp("created_at");
                    return new Player(id, name, createdAt);
                }
            }
        } catch (SQLException e) {
            lastErrorMessage = "Database error fetching player by ID: " + e.getMessage();
            System.err.println("❌ " + lastErrorMessage);
        }
        return null;
    }

    /**
     * Checks if a player exists by username.
     */
    public boolean playerExists(String rawName) {
        String playerName = sanitizeName(rawName);
        if (playerName == null) {
            return false;
        }

        String sql = "SELECT 1 FROM players WHERE player_name = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, playerName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("❌ Database error checking player: " + e.getMessage());
            return false;
        }
    }

    /**
     * Sanitizes and validates the player's name.
     */
    public static String sanitizeName(String name) {
        if (name == null) {
            return null;
        }
        String trimmed = name.trim();
        if (trimmed.length() < 2 || trimmed.length() > 50) {
            return null;
        }
        if (!trimmed.matches("^[a-zA-Z0-9_ ]+$")) {
            return null;
        }
        return trimmed;
    }
}
