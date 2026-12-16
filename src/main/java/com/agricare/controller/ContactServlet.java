package com.agricare.controller;

import com.agricare.dao.ContactDAO;
import com.agricare.model.ContactMessage;
import com.agricare.util.JsonUtil;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Validates and persists contact form submissions to MySQL.
 * Does not claim to send external emails unless SMTP integration is configured.
 */
@WebServlet(name = "ContactServlet", urlPatterns = {"/api/contact"})
public class ContactServlet extends HttpServlet {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final ContactDAO contactDAO = new ContactDAO();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String name;
        String email;
        String subject;
        String message;

        String contentType = req.getContentType();
        if (contentType != null && contentType.toLowerCase().contains("application/json")) {
            String raw = req.getReader().lines().collect(Collectors.joining("\n"));
            try {
                JsonObject json = JsonParser.parseString(raw).getAsJsonObject();
                name = getJsonString(json, "name");
                email = getJsonString(json, "email");
                subject = getJsonString(json, "subject");
                message = getJsonString(json, "message");
            } catch (Exception e) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Malformed JSON payload.");
                return;
            }
        } else {
            name = trim(req.getParameter("name"));
            email = trim(req.getParameter("email"));
            subject = trim(req.getParameter("subject"));
            message = trim(req.getParameter("message"));
        }

        if (name.length() < 2 || name.length() > 120) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please enter your name (2-120 characters).");
            return;
        }
        if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 160) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please provide a valid email address.");
            return;
        }
        if (subject.length() < 3 || subject.length() > 200) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Subject must be between 3 and 200 characters.");
            return;
        }
        if (message.length() < 10 || message.length() > 4000) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Message must be between 10 and 4000 characters.");
            return;
        }

        ContactMessage contact = new ContactMessage();
        contact.setName(name);
        contact.setEmail(email);
        contact.setSubject(subject);
        contact.setMessage(message);
        contact.setStatus("NEW");

        try {
            long id = contactDAO.insert(contact);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", id);
            result.put("storedInDatabase", true);
            result.put("emailDispatched", false);
            result.put("message",
                    "Your inquiry has been saved to the AgriCare database (Reference #" + id + ").");
            JsonUtil.writeSuccess(resp, result);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Unable to save your message because the database is unavailable: " + e.getMessage());
        }
    }

    private String getJsonString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString().trim();
    }

    private String trim(String val) {
        return val == null ? "" : val.trim();
    }
}
