package com.example.data.local

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private val random = SecureRandom()
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun cleanEmail(email: String): String = email.trim().lowercase()

    fun isValidEmail(email: String): Boolean = emailRegex.matches(email.trim())

    fun maskEmail(email: String): String {
        val cleaned = cleanEmail(email)
        val atIdx = cleaned.indexOf('@')
        if (atIdx <= 0) return cleaned
        return "${cleaned.first()}***${cleaned.substring(atIdx)}"
    }

    fun passwordProblems(password: String, confirmPassword: String): List<String> {
        val errors = mutableListOf<String>()
        if (password.length < 8) {
            errors.add("Password must be at least 8 characters long.")
        }
        if (!password.any { it.isLetter() } || !password.any { it.isDigit() }) {
            errors.add("Password must include both letters and numbers.")
        }
        if (password != confirmPassword) {
            errors.add("Passwords do not match.")
        }
        return errors
    }

    fun hashSecret(secret: String): String {
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val hash = pbkdf2(secret.toCharArray(), salt)
        return "${toHex(salt)}:${toHex(hash)}"
    }

    fun verifySecret(secret: String, stored: String?): Boolean {
        if (stored.isNullOrBlank()) return false
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = fromHex(parts[0]) ?: return false
        val expected = fromHex(parts[1]) ?: return false
        val actual = pbkdf2(secret.toCharArray(), salt)
        return MessageDigest.isEqual(expected, actual)
    }

    fun generateSixDigitCode(): String {
        val num = 100_000 + random.nextInt(900_000)
        return num.toString()
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun toHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
