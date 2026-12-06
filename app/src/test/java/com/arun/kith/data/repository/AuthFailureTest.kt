package com.arun.kith.data.repository

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AuthFailureTest {

    /**
     * Mirrors the shape of FirebaseFirestoreException: a class named
     * *FirestoreException with a getCode() method. Kept local so the test runs
     * without loading the Firestore class initializer on the JVM.
     */
    private class FakeFirestoreException(private val codeName: String) : RuntimeException(codeName) {
        @Suppress("unused")
        fun getCode(): Code = Code(codeName)
    }

    private class Code(private val value: String) {
        override fun toString(): String = value
    }

    @Test
    fun networkAndTimeoutsAreTransient() {
        assertThat(AuthFailure.isTransient(UnknownHostException("no dns"))).isTrue()
        assertThat(AuthFailure.isTransient(SocketTimeoutException("slow"))).isTrue()
        assertThat(AuthFailure.isTransient(IOException("socket closed"))).isTrue()
        assertThat(AuthFailure.isTransient(FakeFirestoreException("UNAVAILABLE"))).isTrue()
        assertThat(AuthFailure.isTransient(FakeFirestoreException("DEADLINE_EXCEEDED"))).isTrue()
        assertThat(AuthFailure.isTransient(FakeFirestoreException("ABORTED"))).isTrue()
    }

    @Test
    fun wrappedTransientCausesAreDetected() {
        val wrapped = IllegalStateException("bootstrap failed", IOException("offline"))
        assertThat(AuthFailure.isTransient(wrapped)).isTrue()

        val wrappedFirestore = IllegalStateException(
            "bootstrap failed",
            FakeFirestoreException("UNAVAILABLE")
        )
        assertThat(AuthFailure.isTransient(wrappedFirestore)).isTrue()
    }

    @Test
    fun authorizationAnswersAreNotTransient() {
        assertThat(AuthFailure.isTransient(FakeFirestoreException("PERMISSION_DENIED"))).isFalse()
        assertThat(AuthFailure.isTransient(FakeFirestoreException("NOT_FOUND"))).isFalse()
        assertThat(AuthFailure.isTransient(FakeFirestoreException("INVALID_ARGUMENT"))).isFalse()
        assertThat(AuthFailure.isTransient(IllegalStateException("bad invite"))).isFalse()
    }
}
