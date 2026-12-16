package com.agricare.util;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.util.UUID;

/**
 * Manages anonymous scan session tokens and optional authenticated user IDs.
 */
public final class SessionUtil {

    public static final String SESSION_ATTR_TOKEN = "agricareSessionToken";
    public static final String SESSION_ATTR_USER_ID = "agricareUserId";
    public static final String COOKIE_NAME = "AGRICARE_SESSION";
    private static final int COOKIE_MAX_AGE_SECONDS = 30 * 24 * 60 * 60; // 30 days

    private SessionUtil() {
    }

    public static String getOrCreateSessionToken(HttpServletRequest req, HttpServletResponse resp) {
        HttpSession session = req.getSession(true);
        Object attr = session.getAttribute(SESSION_ATTR_TOKEN);
        if (attr instanceof String token && isValidToken(token)) {
            return token;
        }

        Cookie[] cookies = req.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (COOKIE_NAME.equals(cookie.getName()) && isValidToken(cookie.getValue())) {
                    session.setAttribute(SESSION_ATTR_TOKEN, cookie.getValue());
                    return cookie.getValue();
                }
            }
        }

        String newToken = UUID.randomUUID().toString().replace("-", "");
        session.setAttribute(SESSION_ATTR_TOKEN, newToken);

        if (resp != null) {
            Cookie cookie = new Cookie(COOKIE_NAME, newToken);
            cookie.setHttpOnly(true);
            cookie.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
            cookie.setMaxAge(COOKIE_MAX_AGE_SECONDS);
            resp.addCookie(cookie);
        }
        return newToken;
    }

    public static Long getAuthenticatedUserId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object val = session.getAttribute(SESSION_ATTR_USER_ID);
        if (val instanceof Long id) {
            return id;
        }
        if (val instanceof Number n) {
            return n.longValue();
        }
        return null;
    }

    private static boolean isValidToken(String token) {
        return token != null && token.matches("[a-fA-F0-9]{32}");
    }
}
