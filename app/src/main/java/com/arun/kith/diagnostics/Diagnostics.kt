package com.arun.kith.diagnostics

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.core.content.edit
import com.arun.kith.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.gson.Gson
import com.google.android.gms.tasks.Tasks
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Crash and error reporting into the `diagnostics` collection.
 *
 * Reports are written to a small JSON file first, synchronously, so a crash that
 * kills the process still leaves the report behind. A background thread uploads
 * the queue to Firestore and deletes each file only after the server
 * acknowledges it. Anything left over is retried on the next app start.
 *
 * Writes are create-only: rules let a user file their own report (or a
 * signed-out crash with a null uid) and nobody read the collection from the app.
 */
object Diagnostics {
    private const val PREFS = "kith.diagnostics"
    private const val KEY_INSTALL_ID = "installId"
    private const val QUEUE_DIR = "diagnostics"
    private const val UPLOAD_TIMEOUT_SECONDS = 20L

    private val lock = Any()
    private val breadcrumbs = ArrayDeque<String>()
    private val gson = Gson()
    private val flushExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "kith-diagnostics").apply { isDaemon = true }
    }
    private val flushScheduled = AtomicBoolean(false)

    @Volatile
    private var sink: ((Map<String, Any?>) -> Any)? = null

    @Volatile
    private var queueDir: File? = null

    @Volatile
    private var installId: String = ""

    @Volatile
    private var sessionId: String = ""

    @Volatile
    private var userId: String? = null

    @Volatile
    private var deviceLabel: String = ""

    @Volatile
    private var installed = false

    fun install(context: Application) {
        if (installed) return
        installed = true

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        installId = prefs.getString(KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit { putString(KEY_INSTALL_ID, it) }
        }
        sessionId = UUID.randomUUID().toString()
        deviceLabel = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .replaceFirstChar { it.uppercase() }
        queueDir = File(context.filesDir, QUEUE_DIR)

        if (FirebaseApp.getApps(context).isNotEmpty()) {
            sink = { report ->
                FirebaseFirestore.getInstance()
                    .collection("diagnostics")
                    .add(report)
            }
        }

        breadcrumb("app:start")
        scheduleFlush()

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                report(
                    kind = "crash",
                    throwable = throwable,
                    threadName = thread?.name ?: "unknown"
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun setUser(uid: String?) {
        userId = uid
        // A crash queued while signed out becomes uploadable once the account is
        // allowlisted, so retry the queue at the sign-in boundary.
        scheduleFlush()
    }

    /** Test hook: allows a fresh install against a new Robolectric application. */
    internal fun resetForTests() {
        synchronized(lock) { breadcrumbs.clear() }
        sink = null
        queueDir = null
        installId = ""
        sessionId = ""
        userId = null
        deviceLabel = ""
        installed = false
        flushScheduled.set(false)
    }

    fun breadcrumb(event: String) {
        val seconds = SystemClock.elapsedRealtime() / 1000
        synchronized(lock) {
            breadcrumbs.addLast("${seconds}s $event")
            while (breadcrumbs.size > CrashReportFactory.MAX_BREADCRUMBS) {
                breadcrumbs.removeFirst()
            }
        }
    }

    fun recordCaughtError(
        tag: String,
        throwable: Throwable,
        extra: Map<String, Any?> = emptyMap()
    ) {
        breadcrumb("error:$tag")
        report(
            kind = "error",
            throwable = throwable,
            threadName = Thread.currentThread().name,
            extra = extra + ("tag" to tag)
        )
    }

    private fun report(
        kind: String,
        throwable: Throwable?,
        threadName: String,
        extra: Map<String, Any?> = emptyMap()
    ) {
        val snapshot = synchronized(lock) { breadcrumbs.toList() }
        val document = CrashReportFactory.build(
            kind = kind,
            throwable = throwable,
            threadName = threadName,
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildType = BuildConfig.BUILD_TYPE,
            androidSdk = Build.VERSION.SDK_INT,
            device = deviceLabel,
            locale = Locale.getDefault().toLanguageTag(),
            uid = userId,
            installId = installId,
            sessionId = sessionId,
            breadcrumbs = snapshot,
            nowEpochMs = System.currentTimeMillis(),
            extra = extra
        )

        // Synchronous on purpose: this is the crash path.
        runCatching {
            val dir = queueDir ?: return
            dir.mkdirs()
            File(dir, "${UUID.randomUUID()}.json").writeText(gson.toJson(document))
        }
        scheduleFlush()
    }

    private fun scheduleFlush() {
        if (sink == null) return
        if (!flushScheduled.compareAndSet(false, true)) return
        flushExecutor.execute {
            try {
                flushQueue()
            } finally {
                flushScheduled.set(false)
            }
        }
    }

    private fun flushQueue() {
        val write = sink ?: return
        val dir = queueDir ?: return
        val files = dir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
        for (file in files) {
            val report = runCatching {
                @Suppress("UNCHECKED_CAST")
                gson.fromJson(file.readText(), Map::class.java) as Map<String, Any?>
            }.getOrNull()
            if (report == null) {
                file.delete()
                continue
            }
            val delivered = runCatching {
                val task = write(report + ("createdAt" to FieldValue.serverTimestamp()))
                @Suppress("UNCHECKED_CAST")
                Tasks.await(task as com.google.android.gms.tasks.Task<*>, UPLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                true
            }.getOrDefault(false)
            if (delivered) {
                file.delete()
            }
        }
    }
}
