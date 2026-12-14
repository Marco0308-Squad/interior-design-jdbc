package com.interior.dao;

import com.interior.db.DB;
import com.interior.model.Material;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MaterialDao {

    public List<Material> findByProject(int projectId) {
        String sql = "SELECT id, project_id, name, quantity, unit_cost FROM materials WHERE project_id = ? ORDER BY id DESC";
        List<Material> list = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch materials", e);
        }
        return list;
    }

    public Material insert(Material m) {
        String sql = "INSERT INTO materials (project_id, name, quantity, unit_cost) VALUES (?, ?, ?, ?)";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, m.projectId);
            ps.setString(2, m.name);
            ps.setBigDecimal(3, m.quantity == null ? BigDecimal.ONE : m.quantity);
            ps.setBigDecimal(4, m.unitCost == null ? BigDecimal.ZERO : m.unitCost);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) m.id = keys.getInt(1);
            }
            return m;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert material", e);
        }
    }

    public boolean delete(int id) {
        String sql = "DELETE FROM materials WHERE id = ?";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete material", e);
        }
    }

    public BigDecimal totalForProject(int projectId) {
        String sql = "SELECT COALESCE(SUM(quantity * unit_cost), 0) AS total FROM materials WHERE project_id = ?";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal("total");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to total materials", e);
        }
    }

    private Material map(ResultSet rs) throws SQLException {
        Material m = new Material();
        m.id = rs.getInt("id");
        m.projectId = rs.getInt("project_id");
        m.name = rs.getString("name");
        m.quantity = rs.getBigDecimal("quantity");
        m.unitCost = rs.getBigDecimal("unit_cost");
        return m;
    }
}
