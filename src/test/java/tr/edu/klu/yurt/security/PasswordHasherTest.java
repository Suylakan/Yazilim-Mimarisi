package tr.edu.klu.yurt.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void verifiesCorrectPasswordAndRejectsWrongOne() {
        HashedPassword stored = hasher.hash("Gizli-Şifre1");

        assertTrue(hasher.verify("Gizli-Şifre1", stored.hash(), stored.salt()));
        assertFalse(hasher.verify("gizli-şifre1", stored.hash(), stored.salt()));
        assertFalse(hasher.verify("", stored.hash(), stored.salt()));
    }

    @Test
    void doesNotStorePlainTextAndUsesRandomSalt() {
        HashedPassword first = hasher.hash("AyniSifre");
        HashedPassword second = hasher.hash("AyniSifre");

        assertFalse(first.hash().contains("AyniSifre"));
        assertNotEquals(first.salt(), second.salt());
        assertNotEquals(first.hash(), second.hash());
    }

    @Test
    void rejectsMissingOrMalformedStoredValues() {
        HashedPassword stored = hasher.hash("abc");

        assertFalse(hasher.verify(null, stored.hash(), stored.salt()));
        assertFalse(hasher.verify("abc", null, stored.salt()));
        assertFalse(hasher.verify("abc", "base64-degil!!", stored.salt()));
    }
}
