package com.nutriai.db;

import com.nutriai.exception.StorageException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Conexiunea la baza de date SQLite si crearea tabelelor (la prima pornire). */
public class Database {

    private final String url;
    private final Path file;

    public Database(Path dbFile) throws StorageException {
        this.file = dbFile.toAbsolutePath();
        this.url = "jdbc:sqlite:" + this.file;
        try {
            Path parent = this.file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Connection c = connect(); Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE IF NOT EXISTS users (
                            id            INTEGER PRIMARY KEY AUTOINCREMENT,
                            username      TEXT NOT NULL UNIQUE COLLATE NOCASE,
                            password_hash TEXT NOT NULL,
                            created_at    TEXT NOT NULL DEFAULT (datetime('now', 'localtime'))
                        )
                        """);
                st.execute("""
                        CREATE TABLE IF NOT EXISTS history (
                            id           INTEGER PRIMARY KEY AUTOINCREMENT,
                            user_id      INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                            product_name TEXT NOT NULL,
                            brand        TEXT NOT NULL,
                            product_json TEXT NOT NULL,
                            created_at   TEXT NOT NULL DEFAULT (datetime('now', 'localtime'))
                        )
                        """);
                st.execute("CREATE INDEX IF NOT EXISTS idx_history_user ON history(user_id, id)");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS favorites (
                            id           INTEGER PRIMARY KEY AUTOINCREMENT,
                            user_id      INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                            product_name TEXT NOT NULL,
                            brand        TEXT NOT NULL,
                            product_json TEXT NOT NULL,
                            created_at   TEXT NOT NULL DEFAULT (datetime('now', 'localtime')),
                            UNIQUE (user_id, product_name, brand)
                        )
                        """);
            }
        } catch (IOException | SQLException e) {
            throw new StorageException("Nu pot inițializa baza de date la " + this.file, e);
        }
    }

    public Path getFile() {
        return file;
    }

    /** Deschide o conexiune noua (se inchide cu try-with-resources). */
    public Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        return c;
    }
}
