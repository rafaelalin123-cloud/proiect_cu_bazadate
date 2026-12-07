package com.nutriai.db;

import com.nutriai.exception.StorageException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** Acces la tabelul "users". */
public class UserRepository {

    /** Utilizator din baza de date (include hash-ul parolei; nu se trimite niciodata catre browser). */
    public record User(long id, String username, String passwordHash) {
    }

    private final Database db;

    public UserRepository(Database db) {
        this.db = db;
    }

    public Optional<User> findByUsername(String username) throws StorageException {
        String sql = "SELECT id, username, password_hash FROM users WHERE username = ?";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new User(rs.getLong("id"), rs.getString("username"),
                            rs.getString("password_hash")));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new StorageException("Citirea utilizatorului a eșuat.", e);
        }
    }

    /** Creeaza un utilizator. Intoarce id-ul nou sau null daca numele exista deja. */
    public Long create(String username, String passwordHash) throws StorageException {
        String sql = "INSERT INTO users (username, password_hash) VALUES (?, ?)";
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new StorageException("Contul nu a putut fi creat.", null);
        } catch (SQLException e) {
            String msg = e.getMessage();
            if (msg != null && msg.contains("UNIQUE")) {
                return null;
            }
            throw new StorageException("Crearea contului a eșuat.", e);
        }
    }
}
