package com.arun.kith.data

import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.repository.InMemoryKithRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SeenReceiptsTest {

    @Test
    fun openingAnIncomingSnapCreatesAReceiptForTheSender() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val incoming = repo.snaps.value.first { it.senderUid != "uid_me" }

        assertThat(repo.markSnapViewed(incoming.id).isSuccess).isTrue()

        val receipts = repo.loadSeenReceipts(incoming.id).getOrThrow()
        assertThat(receipts.map { it.uid }).containsExactly("uid_me")
    }

    @Test
    fun ownSnapDoesNotCreateAReceipt() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val own = repo.snaps.value.first { it.senderUid == "uid_me" }

        repo.markSnapViewed(own.id)

        assertThat(repo.loadSeenReceipts(own.id).getOrThrow()).isEmpty()
    }
}
