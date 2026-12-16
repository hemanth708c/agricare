package com.agricare.dao;

import com.agricare.model.ContactMessage;
import com.agricare.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * JDBC Data Access Object for persisting validated contact form inquiries.
 */
public class ContactDAO {

    public long insert(ContactMessage msg) throws SQLException {
        String sql = """
                INSERT INTO contact_messages (name, email, subject, message, status)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, msg.getName());
            ps.setString(2, msg.getEmail());
            ps.setString(3, msg.getSubject());
            ps.setString(4, msg.getMessage());
            ps.setString(5, msg.getStatus() != null ? msg.getStatus() : "NEW");
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    msg.setId(id);
                    return id;
                }
            }
        }
        return -1L;
    }
}
