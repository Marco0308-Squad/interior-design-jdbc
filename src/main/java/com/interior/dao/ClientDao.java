package com.interior.dao;

import com.interior.db.DB;
import com.interior.model.Client;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ClientDao {

    public List<Client> findAll() {
        String sql = "SELECT id, name, phone, email, city FROM clients ORDER BY id DESC";
        List<Client> list = new ArrayList<>();
        try (Connection c = DB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch clients", e);
        }
        return list;
    }

    public Client findById(int id) {
        String sql = "SELECT id, name, phone, email, city FROM clients WHERE id = ?";
        try (Connection c = DB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
                return null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch client " + id, e);
        }
    }

    public Client insert(Client c) {
        String sql = "INSERT INTO clients (name, phone, email, city) VALUES (?, ?, ?, ?)";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.name);
            ps.setString(2, c.phone);
            ps.setString(3, c.email);
            ps.setString(4, c.city);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) c.id = keys.getInt(1);
            }
            return c;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert client", e);
        }
    }

    public boolean delete(int id) {
        String sql = "DELETE FROM clients WHERE id = ?";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete client (may have projects)", e);
        }
    }

    private Client map(ResultSet rs) throws SQLException {
        return new Client(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("city")
        );
    }
}
