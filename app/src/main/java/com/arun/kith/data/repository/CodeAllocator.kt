package com.arun.kith.data.repository

import java.security.SecureRandom
import java.util.Random

/**
 * Generates the two short codes Kith shows to people: friend codes and app
 * invites. Six characters from a 32-symbol alphabet (no 0/O, 1/I) gives about
 * 1.07 billion combinations per prefix. Creation checks Firestore for a clash
 * and retries, so a collision never silently overwrites another account.
 */
object CodeAllocator {
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val DEFAULT_LENGTH = 6

    fun randomCode(
        random: Random = SecureRandom(),
        prefix: String = "",
        length: Int = DEFAULT_LENGTH
    ): String {
        require(length in 4..12) { "Code length must be between 4 and 12" }
        val suffix = buildString(length) {
            repeat(length) {
                append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
        }
        return prefix + suffix
    }

    suspend fun allocate(
        random: Random = SecureRandom(),
        prefix: String = "",
        length: Int = DEFAULT_LENGTH,
        attempts: Int = 8,
        isTaken: suspend (String) -> Boolean
    ): String {
        repeat(attempts) {
            val candidate = randomCode(random, prefix, length)
            if (!isTaken(candidate)) return candidate
        }
        error("Could not allocate a unique code after $attempts attempts")
    }
}
