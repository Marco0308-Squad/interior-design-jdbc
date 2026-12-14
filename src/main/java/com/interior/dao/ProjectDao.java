package com.interior.dao;

import com.interior.db.DB;
import com.interior.model.Project;

import java.sql.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ProjectDao {

    private static final String BASE_SELECT =
            "SELECT p.id, p.client_id, c.name AS client_name, p.title, p.room_type, p.style, " +
            "p.budget, p.status, p.start_date, p.due_date, p.notes " +
            "FROM projects p JOIN clients c ON c.id = p.client_id ";

    public List<Project> findAll(String status) {
        String sql = BASE_SELECT + (status != null && !status.isBlank() ? "WHERE p.status = ? " : "") + "ORDER BY p.id DESC";
        List<Project> list = new ArrayList<>();
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (status != null && !status.isBlank()) ps.setString(1, status);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch projects", e);
        }
        return list;
    }

    public Project findById(int id) {
        String sql = BASE_SELECT + "WHERE p.id = ?";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch project " + id, e);
        }
    }

    public Project insert(Project p) {
        String sql = "INSERT INTO projects (client_id, title, room_type, style, budget, status, start_date, due_date, notes) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, p);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) p.id = keys.getInt(1);
            }
            return findById(p.id);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert project", e);
        }
    }

    public Project update(int id, Project p) {
        String sql = "UPDATE projects SET client_id=?, title=?, room_type=?, style=?, budget=?, status=?, start_date=?, due_date=?, notes=? WHERE id=?";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, p);
            ps.setInt(10, id);
            ps.executeUpdate();
            return findById(id);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update project " + id, e);
        }
    }

    public boolean updateStatus(int id, String status) {
        String sql = "UPDATE projects SET status = ? WHERE id = ?";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update status", e);
        }
    }

    public boolean delete(int id) {
        // materials removed by FK cascade
        String sql = "DELETE FROM projects WHERE id = ?";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete project " + id, e);
        }
    }

    public Map<String, Object> stats() {
        Map<String, Object> out = new LinkedHashMap<>();
        String sql = "SELECT " +
                "COUNT(*) AS total, " +
                "SUM(status='PLANNED') AS planned, " +
                "SUM(status='IN_PROGRESS') AS in_progress, " +
                "SUM(status='COMPLETED') AS completed, " +
                "COALESCE(SUM(budget),0) AS total_budget, " +
                "COALESCE(AVG(budget),0) AS avg_budget " +
                "FROM projects";
        try (Connection conn = DB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                out.put("total", rs.getInt("total"));
                out.put("planned", rs.getInt("planned"));
                out.put("inProgress", rs.getInt("in_progress"));
                out.put("completed", rs.getInt("completed"));
                out.put("totalBudget", rs.getBigDecimal("total_budget"));
                out.put("avgBudget", rs.getBigDecimal("avg_budget"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch stats", e);
        }
        return out;
    }

    private void bind(PreparedStatement ps, Project p) throws SQLException {
        ps.setInt(1, p.clientId);
        ps.setString(2, p.title);
        ps.setString(3, p.roomType);
        ps.setString(4, p.style);
        ps.setBigDecimal(5, p.budget == null ? BigDecimal.ZERO : p.budget);
        ps.setString(6, p.status == null || p.status.isBlank() ? "PLANNED" : p.status);
        if (p.startDate == null || p.startDate.isBlank()) ps.setNull(7, Types.DATE); else ps.setString(7, p.startDate);
        if (p.dueDate == null || p.dueDate.isBlank()) ps.setNull(8, Types.DATE); else ps.setString(8, p.dueDate);
        ps.setString(9, p.notes);
    }

    private Project map(ResultSet rs) throws SQLException {
        Project p = new Project();
        p.id = rs.getInt("id");
        p.clientId = rs.getInt("client_id");
        p.clientName = rs.getString("client_name");
        p.title = rs.getString("title");
        p.roomType = rs.getString("room_type");
        p.style = rs.getString("style");
        p.budget = rs.getBigDecimal("budget");
        p.status = rs.getString("status");
        Date sd = rs.getDate("start_date");
        Date dd = rs.getDate("due_date");
        p.startDate = sd == null ? null : sd.toString();
        p.dueDate = dd == null ? null : dd.toString();
        p.notes = rs.getString("notes");
        return p;
    }
}
