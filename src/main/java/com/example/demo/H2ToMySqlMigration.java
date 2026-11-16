package com.example.demo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class H2ToMySqlMigration {
    public static void main(String[] args) throws SQLException {
        Map<String, String> environment = System.getenv();
        String mysqlUrl = environment.getOrDefault(
            "SCADULE_DB_URL",
            "jdbc:mysql://localhost:3306/scadule?useSSL=false&serverTimezone=Asia/Tokyo"
        );
        String username = environment.getOrDefault("SCADULE_DB_USERNAME", "scadule");
        String password = environment.getOrDefault("SCADULE_DB_PASSWORD", "");
        List<LegacyDatabase> sources = findSources(environment);
        if (sources.isEmpty()) {
            throw new IllegalStateException("No legacy H2 database files were found.");
        }

        try (Connection mysql = DriverManager.getConnection(mysqlUrl, username, password)) {
            mysql.setAutoCommit(false);
            try {
                createMigrationTable(mysql);
                int imported = 0;
                for (LegacyDatabase source : sources) {
                    imported += importDatabase(mysql, source);
                }
                mysql.commit();
                System.out.println("Imported " + imported + " schedules from " + sources.size() + " H2 database(s).");
            } catch (SQLException | RuntimeException e) {
                mysql.rollback();
                throw e;
            }
        }
    }

    private static List<LegacyDatabase> findSources(Map<String, String> environment) {
        Path webDatabase = Path.of(environment.getOrDefault("SCADULE_H2_WEB_DB", "data/scheduledb"));
        Path desktopDatabase = Path.of(environment.getOrDefault(
            "SCADULE_H2_DESKTOP_DB",
            Path.of(System.getProperty("user.home"), "ScaduleDesktop", "schedules").toString()
        ));
        List<LegacyDatabase> sources = new ArrayList<>();
        addIfPresent(sources, "web", webDatabase);
        addIfPresent(sources, "desktop", desktopDatabase);
        return sources;
    }

    private static void addIfPresent(List<LegacyDatabase> sources, String name, Path databasePath) {
        if (Files.exists(Path.of(databasePath + ".mv.db")) || Files.exists(Path.of(databasePath + ".h2.db"))) {
            sources.add(new LegacyDatabase(name, databasePath.toAbsolutePath().normalize()));
        }
    }

    private static void createMigrationTable(Connection mysql) throws SQLException {
        try (Statement statement = mysql.createStatement()) {
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS scadule_h2_migration (" +
                "source_name VARCHAR(32) NOT NULL, " +
                "source_id BIGINT NOT NULL, " +
                "target_id BIGINT NOT NULL, " +
                "PRIMARY KEY (source_name, source_id))"
            );
        }
    }

    private static int importDatabase(Connection mysql, LegacyDatabase source) throws SQLException {
        String h2Url = "jdbc:h2:file:" + source.path().toString().replace('\\', '/') + ";ACCESS_MODE_DATA=r";
        int imported = 0;
        try (Connection h2 = DriverManager.getConnection(h2Url, "sa", "");
             Statement query = h2.createStatement();
             ResultSet rows = query.executeQuery("SELECT id, title, date FROM schedules")) {
            while (rows.next()) {
                if (importSchedule(mysql, source.name(), rows.getLong("id"), rows.getString("title"), rows.getString("date"))) {
                    imported++;
                }
            }
        }
        System.out.println("Read H2 database: " + source.path());
        return imported;
    }

    private static boolean importSchedule(
        Connection mysql,
        String sourceName,
        long sourceId,
        String title,
        String date
    ) throws SQLException {
        try (PreparedStatement lookup = mysql.prepareStatement(
            "SELECT target_id FROM scadule_h2_migration WHERE source_name = ? AND source_id = ?"
        )) {
            lookup.setString(1, sourceName);
            lookup.setLong(2, sourceId);
            try (ResultSet existing = lookup.executeQuery()) {
                if (existing.next()) {
                    return false;
                }
            }
        }

        long targetId;
        try (PreparedStatement insert = mysql.prepareStatement(
            "INSERT INTO schedules (title, date) VALUES (?, ?)",
            Statement.RETURN_GENERATED_KEYS
        )) {
            insert.setString(1, title);
            insert.setString(2, date);
            insert.executeUpdate();
            try (ResultSet generatedKeys = insert.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new SQLException("MySQL did not return an ID for an imported schedule.");
                }
                targetId = generatedKeys.getLong(1);
            }
        }

        try (PreparedStatement record = mysql.prepareStatement(
            "INSERT INTO scadule_h2_migration (source_name, source_id, target_id) VALUES (?, ?, ?)"
        )) {
            record.setString(1, sourceName);
            record.setLong(2, sourceId);
            record.setLong(3, targetId);
            record.executeUpdate();
        }
        return true;
    }

    private record LegacyDatabase(String name, Path path) {
    }
}
