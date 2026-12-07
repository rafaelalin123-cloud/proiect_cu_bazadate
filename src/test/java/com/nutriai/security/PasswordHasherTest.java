package com.nutriai.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    @Test
    void verifyAcceptsCorrectPassword() {
        String stored = PasswordHasher.hash("parola123");
        assertTrue(PasswordHasher.verify("parola123", stored));
    }

    @Test
    void verifyRejectsWrongPassword() {
        String stored = PasswordHasher.hash("parola123");
        assertFalse(PasswordHasher.verify("altaParola", stored));
    }

    @Test
    void verifyIsCaseSensitive() {
        String stored = PasswordHasher.hash("Parola123");
        assertFalse(PasswordHasher.verify("parola123", stored));
    }

    @Test
    void samePasswordGivesDifferentHashesBecauseOfSalt() {
        String first = PasswordHasher.hash("parola123");
        String second = PasswordHasher.hash("parola123");
        assertNotEquals(first, second);
        // ambele trebuie totusi sa valideze parola
        assertTrue(PasswordHasher.verify("parola123", first));
        assertTrue(PasswordHasher.verify("parola123", second));
    }

    @Test
    void hashHasExpectedFormat() {
        String stored = PasswordHasher.hash("parola123");
        String[] parts = stored.split(":");

        assertEquals(3, parts.length);
        assertEquals("120000", parts[0]);
        assertEquals(16, Base64.getDecoder().decode(parts[1]).length); // salt
        assertEquals(32, Base64.getDecoder().decode(parts[2]).length); // 256 biti
    }

    @Test
    void hashDoesNotContainPlainPassword() {
        String stored = PasswordHasher.hash("parola123");
        assertFalse(stored.contains("parola123"));
    }

    @Test
    void verifyReturnsFalseForMalformedStoredValue() {
        assertFalse(PasswordHasher.verify("parola123", "nu-are-formatul-bun"));
        assertFalse(PasswordHasher.verify("parola123", "1:2"));
        assertFalse(PasswordHasher.verify("parola123", ""));
    }

    @Test
    void verifyReturnsFalseWhenIterationsIsNotANumber() {
        assertFalse(PasswordHasher.verify("parola123", "abc:AAAA:AAAA"));
    }

    @Test
    void verifyReturnsFalseWhenBase64IsInvalid() {
        assertFalse(PasswordHasher.verify("parola123", "120000:!!!:!!!"));
    }

    @Test
    void verifyRejectsTamperedHash() {
        String stored = PasswordHasher.hash("parola123");
        String[] parts = stored.split(":");
        String tampered = parts[0] + ":" + parts[1] + ":" + Base64.getEncoder().encodeToString(new byte[32]);
        assertFalse(PasswordHasher.verify("parola123", tampered));
    }

    @Test
    void emptyPasswordCanBeHashedAndVerified() {
        String stored = PasswordHasher.hash("");
        assertTrue(PasswordHasher.verify("", stored));
        assertFalse(PasswordHasher.verify("x", stored));
    }
}