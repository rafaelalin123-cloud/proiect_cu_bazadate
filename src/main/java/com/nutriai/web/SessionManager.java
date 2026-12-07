package com.nutriai.web;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sesiuni de login tinute in memorie, identificate printr-un token aleator din cookie. */
public class SessionManager {

    /** O sesiune activa. */
    public record Session(long userId, String username, long expiresAtMillis) {
    }

    private static final long TTL_MILLIS = 12L * 60 * 60 * 1000; // 12 ore
    private static final String COOKIE_NAME = "session";

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public String create(long userId, String username) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Session(userId, username, System.currentTimeMillis() + TTL_MILLIS));
        return token;
    }

    /** Intoarce sesiunea pentru token sau null daca nu exista / a expirat. */
    public Session get(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        Session s = sessions.get(token);
        if (s == null) {
            return null;
        }
        if (s.expiresAtMillis() < System.currentTimeMillis()) {
            sessions.remove(token);
            return null;
        }
        return s;
    }

    public void remove(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    /** Extrage tokenul din antetul Cookie (ex. "a=1; session=abc"). */
    public static String tokenFromCookieHeader(String header) {
        if (header == null) {
            return null;
        }
        for (String part : header.split(";")) {
            String p = part.trim();
            if (p.startsWith(COOKIE_NAME + "=")) {
                return p.substring(COOKIE_NAME.length() + 1);
            }
        }
        return null;
    }

    public static String cookieFor(String token) {
        return COOKIE_NAME + "=" + token + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=" + (TTL_MILLIS / 1000);
    }

    public static String expiredCookie() {
        return COOKIE_NAME + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0";
    }
}
