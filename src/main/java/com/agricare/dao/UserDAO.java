package com.agricare.dao;

import com.agricare.model.User;
import com.agricare.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Optional;

/**
 * JDBC Data Access Object for optional AgriCare user accounts (Local and Google Sign-In).
 */
public class UserDAO {

    private static final String SELECT_COLS =
            "SELECT id, full_name, email, password_hash, auth_provider, google_sub, role, created_at FROM users ";

    public Optional<User> findByEmail(String email) throws SQLException {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String sql = SELECT_COLS + "WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<User> findById(long id) throws SQLException {
        String sql = SELECT_COLS + "WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<User> findByGoogleSub(String googleSub) throws SQLException {
        if (googleSub == null || googleSub.isBlank()) {
            return Optional.empty();
        }
        String sql = SELECT_COLS + "WHERE google_sub = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, googleSub.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public long createUser(User user) throws SQLException {
        String sql = "INSERT INTO users (full_name, email, password_hash, auth_provider, google_sub, role) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getFullName());
            ps.setString(2, user.getEmail());
            if (user.getPasswordHash() != null) {
                ps.setString(3, user.getPasswordHash());
            } else {
                ps.setNull(3, Types.VARCHAR);
            }
            ps.setString(4, user.getAuthProvider() != null ? user.getAuthProvider() : "LOCAL");
            if (user.getGoogleSub() != null) {
                ps.setString(5, user.getGoogleSub());
            } else {
                ps.setNull(5, Types.VARCHAR);
            }
            ps.setString(6, user.getRole() != null ? user.getRole() : "FARMER");
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    user.setId(id);
                    return id;
                }
            }
        }
        return -1L;
    }

    public User upsertGoogleUser(String fullName, String email, String googleSub) throws SQLException {
        String safeName = fullName != null && !fullName.isBlank() ? fullName.trim() : "Google User";
        if (safeName.length() > 120) {
            safeName = safeName.substring(0, 120);
        }

        Optional<User> bySub = findByGoogleSub(googleSub);
        if (bySub.isPresent()) {
            return bySub.get();
        }

        Optional<User> byEmail = findByEmail(email);
        if (byEmail.isPresent()) {
            User existing = byEmail.get();
            String sql = "UPDATE users SET google_sub = ?, full_name = COALESCE(NULLIF(full_name, ''), ?) WHERE id = ?";
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, googleSub);
                ps.setString(2, safeName);
                ps.setLong(3, existing.getId());
                ps.executeUpdate();
            }
            existing.setGoogleSub(googleSub);
            return existing;
        }

        User created = new User();
        created.setFullName(safeName);
        created.setEmail(email);
        created.setPasswordHash(null);
        created.setAuthProvider("GOOGLE");
        created.setGoogleSub(googleSub);
        created.setRole("FARMER");
        createUser(created);
        return created;
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setFullName(rs.getString("full_name"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setAuthProvider(rs.getString("auth_provider"));
        u.setGoogleSub(rs.getString("google_sub"));
        u.setRole(rs.getString("role"));
        u.setCreatedAt(rs.getTimestamp("created_at"));
        return u;
    }
}
