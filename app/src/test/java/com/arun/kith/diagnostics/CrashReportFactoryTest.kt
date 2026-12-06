package com.arun.kith.diagnostics

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class CrashReportFactoryTest {

    private fun build(
        kind: String = "crash",
        throwable: Throwable? = IllegalStateException("boom"),
        breadcrumbs: List<String> = listOf("app:start", "tab:CAMERA"),
        uid: String? = "uid-1",
        extra: Map<String, Any?> = emptyMap()
    ): Map<String, Any?> = CrashReportFactory.build(
        kind = kind,
        throwable = throwable,
        threadName = "main",
        appVersion = "0.1.0",
        versionCode = 3,
        buildType = "debug",
        androidSdk = 35,
        device = "Google Pixel 8",
        locale = "en-IN",
        uid = uid,
        installId = "install-123",
        sessionId = "session-456",
        breadcrumbs = breadcrumbs,
        nowEpochMs = 1_700_000_000_000L,
        extra = extra
    )

    @Test
    fun crashReport_carriesTheContextNeededToReproduce() {
        val report = build()

        assertThat(report["schemaVersion"]).isEqualTo(1)
        assertThat(report["kind"]).isEqualTo("crash")
        assertThat(report["exceptionType"]).isEqualTo("java.lang.IllegalStateException")
        assertThat(report["message"]).isEqualTo("boom")
        assertThat(report["thread"]).isEqualTo("main")
        assertThat(report["appVersion"]).isEqualTo("0.1.0")
        assertThat(report["versionCode"]).isEqualTo(3)
        assertThat(report["buildType"]).isEqualTo("debug")
        assertThat(report["androidSdk"]).isEqualTo(35)
        assertThat(report["device"]).isEqualTo("Google Pixel 8")
        assertThat(report["locale"]).isEqualTo("en-IN")
        assertThat(report["uid"]).isEqualTo("uid-1")
        assertThat(report["installId"]).isEqualTo("install-123")
        assertThat(report["sessionId"]).isEqualTo("session-456")
        assertThat(report["createdAtEpochMs"]).isEqualTo(1_700_000_000_000L)
        @Suppress("UNCHECKED_CAST")
        val crumbs = report["breadcrumbs"] as List<String>
        assertThat(crumbs).containsExactly("app:start", "tab:CAMERA").inOrder()
    }

    @Test
    fun longMessageAndStackTraceAreTruncated() {
        val throwable = IllegalStateException("x".repeat(900)).apply {
            stackTrace = Array(2_000) { index ->
                StackTraceElement("com.arun.kith.SomeClass", "run", "SomeClass.kt", index)
            }
        }

        val report = build(throwable = throwable)

        assertThat((report["message"] as String).length)
            .isEqualTo(CrashReportFactory.MAX_MESSAGE_CHARS)
        assertThat((report["stackTrace"] as String).length)
            .isEqualTo(CrashReportFactory.MAX_STACK_CHARS)
    }

    @Test
    fun breadcrumbsKeepOnlyTheMostRecentEntries() {
        val crumbs = (1..60).map { "event:$it" }

        val report = build(breadcrumbs = crumbs)

        @Suppress("UNCHECKED_CAST")
        val kept = report["breadcrumbs"] as List<String>
        assertThat(kept).hasSize(CrashReportFactory.MAX_BREADCRUMBS)
        assertThat(kept.first()).isEqualTo("event:21")
        assertThat(kept.last()).isEqualTo("event:60")
    }

    @Test
    fun signedOutCrashKeepsANullUid() {
        val report = build(uid = null)

        assertThat(report).containsKey("uid")
        assertThat(report["uid"]).isNull()
    }

    @Test
    fun caughtErrorsCanCarryASmallTag() {
        val report = build(
            kind = "error",
            extra = mapOf("tag" to "send")
        )

        assertThat(report["kind"]).isEqualTo("error")
        assertThat(report["tag"]).isEqualTo("send")
    }

    @Test
    fun emailAddressesAreRedactedFromMessagesStacksAndExtras() {
        val throwable = IllegalStateException(
            "permission denied for arun@example.com writing to users/arun@example.com"
        ).apply {
            stackTrace = arrayOf(
                StackTraceElement(
                    "com.arun.kith.Mailer",
                    "notify",
                    "Mailer.kt",
                    12
                )
            )
        }

        val report = build(
            throwable = throwable,
            breadcrumbs = listOf("auth:ready for arun@example.com"),
            extra = mapOf("email" to "arun@example.com", "count" to 3)
        )

        assertThat(report["message"] as String).doesNotContain("arun@example.com")
        assertThat(report["message"] as String).contains("[email]")
        assertThat(report["stackTrace"] as String).doesNotContain("arun@example.com")
        @Suppress("UNCHECKED_CAST")
        val crumbs = report["breadcrumbs"] as List<String>
        assertThat(crumbs.single()).isEqualTo("auth:ready for [email]")
        assertThat(report["email"]).isEqualTo("[email]")
        assertThat(report["email"] as String).doesNotContain("arun@example.com")
        assertThat(report["count"]).isEqualTo(3)
    }

    @Test
    fun unknownReportKindsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            build(kind = "telemetry")
        }
    }
}
