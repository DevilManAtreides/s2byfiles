package com.s2by.files.core.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.core.content.FileProvider
import com.s2by.files.BuildConfig
import com.s2by.files.core.model.FileItem
import java.io.File

/**
 * Built-in performance log. It records what the app is doing while it stutters:
 *  - slow frames, split into layout, draw, sync and so on, and whether a list was scrolling at the time
 *  - startup steps (including work that blocks the main thread)
 *  - how long folders take to list, sort and open
 *
 * The log is kept in memory (for sharing) and in a rotating file in the cache directory.
 * Share it from Settings > About > Diagnostics after reproducing the stutter.
 */
object PerfLog {
    private const val TAG = "S2byPerf"
    private const val MAX_FILE_BYTES = 512 * 1024L
    private const val MAX_LINES = 4000
    private const val COPY_LINES = 400
    private const val PARALLEL_STAT_FROM = 256

    private val lock = Any()
    private val tail = ArrayDeque<String>()

    @Volatile
    private var dir: File? = null

    @Volatile
    private var handler: Handler? = null

    @Volatile
    private var scrollingIn: String? = null
    private var fileBytes = 0L

    fun init(context: Context) {
        if (dir != null) return
        val d = File(context.cacheDir, "perf").apply { mkdirs() }
        val f = File(d, "perf.log")
        if (f.length() > MAX_FILE_BYTES) {
            File(d, "perf.old.log").delete()
            f.renameTo(File(d, "perf.old.log"))
        }
        fileBytes = f.length()
        handler = Handler(HandlerThread("perf-log").also { it.start() }.looper)
        dir = d
        val rt = Runtime.getRuntime()
        i(
            "session",
            "v${BuildConfig.VERSION_NAME} debugBuild=${BuildConfig.DEBUG} ${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                "cpus=${rt.availableProcessors()} maxHeap=${rt.maxMemory() shr 20}MB",
        )
    }

    private fun sinceStart(): Long = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()

    fun i(tag: String, msg: String) {
        val line = "+${sinceStart()}ms [${Thread.currentThread().name.take(16)}] $tag: $msg"
        synchronized(lock) {
            tail.addLast(line)
            if (tail.size > MAX_LINES) tail.removeFirst()
        }
        Log.i(TAG, line)
        val d = dir ?: return
        handler?.post {
            runCatching {
                val f = File(d, "perf.log")
                f.appendText(line + "\n")
                fileBytes += line.length + 1
                if (fileBytes > MAX_FILE_BYTES) {
                    File(d, "perf.old.log").delete()
                    f.renameTo(File(d, "perf.old.log"))
                    fileBytes = 0
                }
            }
        }
    }

    /** Runs [block] and logs how long it took when that is at least [minMs]. */
    inline fun <T> time(tag: String, label: String = "", minMs: Long = 0, block: () -> T): T {
        val t0 = System.nanoTime()
        try {
            return block()
        } finally {
            val ms = (System.nanoTime() - t0) / 1_000_000
            if (ms >= minMs) i(tag, "$label ${ms}ms")
        }
    }

    /** Lists a folder and logs how long listing and reading file info each took. */
    fun listDir(dir: File): List<FileItem>? {
        val t0 = System.nanoTime()
        val files = dir.listFiles()
        val t1 = System.nanoTime()
        val items = if (files != null && files.size >= PARALLEL_STAT_FROM) {
            // Shared storage answers several requests at once, so big folders are read in parallel.
            files.asList().parallelStream().map { FileItem.of(it) }.collect(java.util.stream.Collectors.toList())
        } else {
            files?.map { FileItem.of(it) }
        }
        val t2 = System.nanoTime()
        i("list", "${dir.path} files=${files?.size ?: -1} listFiles=${(t1 - t0) / 1_000_000}ms stat=${(t2 - t1) / 1_000_000}ms")
        return items
    }

    /** Called when a list or grid starts or stops scrolling, so slow frames can be matched to scrolling. */
    fun scrolling(name: String, inProgress: Boolean) {
        scrollingIn = if (inProgress) name else null
        i("scroll", "${if (inProgress) "start" else "stop"} $name")
    }

    /** Logs slow frames of [activity]'s window. Needs Android 7+; does nothing on older versions. */
    fun watchFrames(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val refresh = activity.window.decorView.display?.refreshRate?.takeIf { it > 0f } ?: 60f
        val budget = 1000f / refresh
        val slowAt = budget * 1.5f
        val thread = HandlerThread("perf-frames").also { it.start() }
        var frames = 0
        var slow = 0
        var worst = 0L
        var summaryAt = SystemClock.uptimeMillis()
        var firstLogged = false
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000
            frames++
            if (total > worst) worst = total
            if (!firstLogged && metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) {
                firstLogged = true
                i("frame", "first frame drawn, ${total}ms")
            }
            if (total >= slowAt) {
                slow++
                fun ms(id: Int) = metrics.getMetric(id) / 1_000_000
                val gpu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) " gpu=${ms(FrameMetrics.GPU_DURATION)}" else ""
                i(
                    "JANK",
                    "${total}ms (budget ${"%.1f".format(budget)}) wait=${ms(FrameMetrics.UNKNOWN_DELAY_DURATION)} input=${ms(FrameMetrics.INPUT_HANDLING_DURATION)} " +
                        "anim=${ms(FrameMetrics.ANIMATION_DURATION)} layout=${ms(FrameMetrics.LAYOUT_MEASURE_DURATION)} draw=${ms(FrameMetrics.DRAW_DURATION)} " +
                        "sync=${ms(FrameMetrics.SYNC_DURATION)} cmd=${ms(FrameMetrics.COMMAND_ISSUE_DURATION)} swap=${ms(FrameMetrics.SWAP_BUFFERS_DURATION)}$gpu " +
                        "scrolling=${scrollingIn ?: "no"}",
                )
            }
            val now = SystemClock.uptimeMillis()
            if (now - summaryAt >= 3000) {
                val rt = Runtime.getRuntime()
                i("frames", "last 3s: frames=$frames slow=$slow worst=${worst}ms heap=${(rt.totalMemory() - rt.freeMemory()) shr 20}MB")
                frames = 0
                slow = 0
                worst = 0
                summaryAt = now
            }
        }
        activity.window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
        i("frame", "watching frames, refresh=${refresh}Hz budget=${"%.1f".format(budget)}ms")
    }

    fun text(lastLines: Int = MAX_LINES): String = synchronized(lock) { tail.toList().takeLast(lastLines).joinToString("\n") }

    fun copyText(): String = text(COPY_LINES)

    fun summary(): String = synchronized(lock) { "${tail.size} lines this session" }

    fun clear() {
        synchronized(lock) { tail.clear() }
        val d = dir ?: return
        handler?.post {
            runCatching {
                File(d, "perf.log").delete()
                File(d, "perf.old.log").delete()
                fileBytes = 0
            }
        }
    }

    /** Opens the share sheet with the log as a text file. */
    fun share(context: Context) {
        val d = dir ?: return
        val out = File(d, "s2byfiles-perf.txt")
        runCatching { out.writeText(text()) }.onFailure { return }
        val uri = runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out) }.getOrNull() ?: return
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, "Share performance log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
    }
}
