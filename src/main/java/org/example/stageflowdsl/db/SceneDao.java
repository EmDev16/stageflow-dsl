package org.example.stageflowdsl.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for saved scenes, using plain JDBC and an embedded H2 database.
 * <p>
 * Every method opens a connection in try-with-resources (so it is always closed) and uses
 * PreparedStatements with {@code ?} parameters (never string concatenation, so no SQL injection).
 * No JavaFX code here: the UI calls these methods on a background thread.
 */
public class SceneDao {

    /** Database file in the user's home folder: ~/.stageflow/scenes.mv.db */
    public static final String DEFAULT_URL = "jdbc:h2:~/.stageflow/scenes";

    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS scene (
                id         BIGINT AUTO_INCREMENT PRIMARY KEY,
                name       VARCHAR(100) NOT NULL UNIQUE,
                script     CLOB NOT NULL,
                updated_at TIMESTAMP NOT NULL
            )""";

    private final String url;

    public SceneDao(String url) throws SQLException {
        this.url = url;
        createTableIfMissing();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url);
    }

    private void createTableIfMissing() throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute(CREATE_TABLE);
        }
    }

    /** Saves a scene. Saving under an existing name updates it instead of making a duplicate. */
    public void save(String name, String script) throws SQLException {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        try (Connection c = connect()) {
            int updated;
            try (PreparedStatement update = c.prepareStatement(
                    "UPDATE scene SET script = ?, updated_at = ? WHERE name = ?")) {
                update.setString(1, script);
                update.setTimestamp(2, now);
                update.setString(3, name);
                updated = update.executeUpdate();
            }
            if (updated == 0) {
                try (PreparedStatement insert = c.prepareStatement(
                        "INSERT INTO scene (name, script, updated_at) VALUES (?, ?, ?)")) {
                    insert.setString(1, name);
                    insert.setString(2, script);
                    insert.setTimestamp(3, now);
                    insert.executeUpdate();
                }
            }
        }
    }

    public List<SavedScene> findAll() throws SQLException {
        List<SavedScene> scenes = new ArrayList<>();
        try (Connection c = connect();
             PreparedStatement ps = c.prepareStatement("SELECT id, name, script, updated_at FROM scene");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                scenes.add(map(rs));
            }
        }
        return scenes;
    }

    public Optional<SavedScene> findByName(String name) throws SQLException {
        try (Connection c = connect();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id, name, script, updated_at FROM scene WHERE name = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public boolean delete(String name) throws SQLException {
        try (Connection c = connect();
             PreparedStatement ps = c.prepareStatement("DELETE FROM scene WHERE name = ?")) {
            ps.setString(1, name);
            return ps.executeUpdate() > 0;
        }
    }

    private static SavedScene map(ResultSet rs) throws SQLException {
        return new SavedScene(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("script"),
                rs.getTimestamp("updated_at").toLocalDateTime());
    }
}
