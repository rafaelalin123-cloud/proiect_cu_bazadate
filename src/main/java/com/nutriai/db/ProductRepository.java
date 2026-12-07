package com.nutriai.db;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.nutriai.exception.StorageException;
import com.nutriai.model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Istoricul si favoritele fiecarui utilizator (tabelele "history" si "favorites"). */
public class ProductRepository {

    /** Un produs salvat, cu data salvarii. */
    public record StoredProduct(long id, Product product, String savedAt) {
    }

    private static final Gson GSON = new Gson();
    private static final int MAX_HISTORY = 50;

    private final Database db;

    public ProductRepository(Database db) {
        this.db = db;
    }

    // ---------- Istoric ----------

    /** Adauga produsul in istoric (daca exista deja, il muta la inceput). Pastreaza ultimele 50. */
    public void addHistory(long userId, Product p) throws StorageException {
        String json = GSON.toJson(p);
        try (Connection c = db.connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement del = c.prepareStatement(
                         "DELETE FROM history WHERE user_id = ? AND product_name = ? AND brand = ?");
                 PreparedStatement ins = c.prepareStatement(
                         "INSERT INTO history (user_id, product_name, brand, product_json) VALUES (?, ?, ?, ?)");
                 PreparedStatement trim = c.prepareStatement(
                         "DELETE FROM history WHERE user_id = ? AND id NOT IN "
                                 + "(SELECT id FROM history WHERE user_id = ? ORDER BY id DESC LIMIT " + MAX_HISTORY + ")")) {
                del.setLong(1, userId);
                del.setString(2, p.name());
                del.setString(3, p.brand());
                del.executeUpdate();

                ins.setLong(1, userId);
                ins.setString(2, p.name());
                ins.setString(3, p.brand());
                ins.setString(4, json);
                ins.executeUpdate();

                trim.setLong(1, userId);
                trim.setLong(2, userId);
                trim.executeUpdate();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new StorageException("Salvarea în istoric a eșuat.", e);
        }
    }

    public List<StoredProduct> history(long userId) throws StorageException {
        return list("SELECT id, product_json, created_at FROM history WHERE user_id = ? ORDER BY id DESC LIMIT "
                + MAX_HISTORY, userId);
    }

    public void clearHistory(long userId) throws StorageException {
        execute("DELETE FROM history WHERE user_id = ?", userId, null, null, null);
    }

    // ---------- Favorite ----------

    public void addFavorite(long userId, Product p) throws StorageException {
        String sql = "INSERT OR IGNORE INTO favorites (user_id, product_name, brand, product_json) VALUES (?, ?, ?, ?)";
        execute(sql, userId, p.name(), p.brand(), GSON.toJson(p));
    }

    public void removeFavorite(long userId, String name, String brand) throws StorageException {
        execute("DELETE FROM favorites WHERE user_id = ? AND product_name = ? AND brand = ?",
                userId, name, brand, null);
    }

    public List<StoredProduct> favorites(long userId) throws StorageException {
        return list("SELECT id, product_json, created_at FROM favorites WHERE user_id = ? ORDER BY id DESC LIMIT 200",
                userId);
    }

    // ---------- interne ----------

    private void execute(String sql, long userId, String a, String b, String c3) throws StorageException {
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            if (a != null) ps.setString(2, a);
            if (b != null) ps.setString(3, b);
            if (c3 != null) ps.setString(4, c3);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Operația în baza de date a eșuat.", e);
        }
    }

    private List<StoredProduct> list(String sql, long userId) throws StorageException {
        List<StoredProduct> out = new ArrayList<>();
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    try {
                        Product p = GSON.fromJson(rs.getString("product_json"), Product.class);
                        if (p != null) {
                            out.add(new StoredProduct(rs.getLong("id"), p, rs.getString("created_at")));
                        }
                    } catch (JsonParseException ignored) {
                        // intrare coruptă - o sărim
                    }
                }
            }
        } catch (SQLException e) {
            throw new StorageException("Citirea din baza de date a eșuat.", e);
        }
        return out;
    }
}
