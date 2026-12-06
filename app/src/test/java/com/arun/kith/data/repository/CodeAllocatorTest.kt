package com.arun.kith.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.Random

class CodeAllocatorTest {

    @Test
    fun randomCodeUsesThePrefixAndAvoidsAmbiguousCharacters() {
        val code = CodeAllocator.randomCode(Random(42), prefix = "KITH-", length = 6)

        assertThat(code).startsWith("KITH-")
        assertThat(code.removePrefix("KITH-")).hasLength(6)
        assertThat(code.removePrefix("KITH-").toList())
            .containsNoneIn(listOf('0', 'O', '1', 'I'))
    }

    @Test
    fun allocateRetriesWhenACodeIsAlreadyTaken() = runTest {
        var calls = 0
        val code = CodeAllocator.allocate(
            random = Random(7),
            prefix = "JOIN-",
            isTaken = {
                calls++
                calls <= 2
            }
        )

        assertThat(calls).isEqualTo(3)
        assertThat(code).startsWith("JOIN-")
    }

    @Test
    fun allocateFailsLoudlyInsteadOfOverwriting() = runTest {
        val result = runCatching {
            CodeAllocator.allocate(attempts = 3, isTaken = { true })
        }

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message)
            .isEqualTo("Could not allocate a unique code after 3 attempts")
    }

    @Test
    fun generatedCodesAreNotObviouslySequential() {
        val random = Random(2026)
        val codes = (1..200).map { CodeAllocator.randomCode(random, "KITH-") }

        assertThat(codes.toSet()).hasSize(200)
    }
}
