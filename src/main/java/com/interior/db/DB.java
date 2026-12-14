package com.interior.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

/**
 * Central place for JDBC connection + schema bootstrap.
 *
 * Configure via environment variables (defaults match docker command in README):
 *   DB_URL  = jdbc:mysql://localhost:3307/interior_design_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
 *   DB_USER = root
 *   DB_PASS = root
 */
public final class DB {
    private static final String URL = env("DB_URL",
            "jdbc:mysql://localhost:3307/interior_design_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    private static final String USER = env("DB_USER", "root");
    private static final String PASS = env("DB_PASS", "root");

    private DB() {}

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }

    /** Create tables + seed demo rows if the DB is empty. */
    public static void init() {
        // wait a bit for MySQL container to be ready
        SQLException last = null;
        for (int attempt = 1; attempt <= 20; attempt++) {
            try (Connection c = getConnection()) {
                runScript(c, "schema.sql");
                seedIfEmpty(c);
                System.out.println("[DB] Connected and ready: " + URL);
                return;
            } catch (SQLException e) {
                last = e;
                System.out.println("[DB] MySQL not ready yet (" + attempt + "/20): " + e.getMessage());
                sleep(1500);
            }
        }
        throw new RuntimeException("Could not connect to MySQL. Is the container running? Check README.md", last);
    }

    private static void seedIfEmpty(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            var rs = st.executeQuery("SELECT COUNT(*) FROM clients");
            rs.next();
            if (rs.getInt(1) == 0) {
                runScript(c, "seed.sql");
                System.out.println("[DB] Seed data inserted.");
            }
        }
    }

    private static void runScript(Connection c, String resource) throws SQLException {
        String sql = readResource(resource);
        // split on semicolons that end statements
        for (String raw : sql.split(";")) {
            String stmt = stripLeadingComments(raw);
            if (stmt.isEmpty()) continue;
            try (Statement st = c.createStatement()) {
                st.execute(stmt);
            }
        }
    }

    private static String stripLeadingComments(String s) {
        StringBuilder out = new StringBuilder();
        for (String line : s.split("\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("--")) continue;
            out.append(line).append('\n');
        }
        return out.toString().trim();
    }

    private static String readResource(String name) {
        try (InputStream in = DB.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) throw new IllegalStateException("Resource not found: " + name);
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return br.lines().collect(Collectors.joining("\n"));
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + name, e);
        }
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
    }

    private static String env(String key, String def) {
        String v = System.getenv(key);
        return (v == null || v.isBlank()) ? def : v;
    }
}
