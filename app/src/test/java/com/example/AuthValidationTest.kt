package com.example

import com.example.data.local.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun `pbkdf2 hash verifies matching secret and rejects wrong secret`() {
        val hash1 = PasswordHasher.hashSecret("CarePass123")
        val hash2 = PasswordHasher.hashSecret("CarePass123")

        // Unique per-hash random salt
        assertFalse(hash1 == hash2)
        assertTrue(PasswordHasher.verifySecret("CarePass123", hash1))
        assertFalse(PasswordHasher.verifySecret("WrongPass123", hash1))
    }

    @Test
    fun `email and password validation catch invalid inputs`() {
        assertTrue(PasswordHasher.isValidEmail("user@example.com"))
        assertFalse(PasswordHasher.isValidEmail("invalid-email"))
        assertEquals("a***@gmail.com", PasswordHasher.maskEmail("alice@gmail.com"))

        assertTrue(PasswordHasher.passwordProblems("short", "short").isNotEmpty())
        assertTrue(PasswordHasher.passwordProblems("onlyletters", "onlyletters").isNotEmpty())
        assertTrue(PasswordHasher.passwordProblems("ValidPass1", "Mismatch1").isNotEmpty())
        assertTrue(PasswordHasher.passwordProblems("ValidPass1", "ValidPass1").isEmpty())
    }
}
