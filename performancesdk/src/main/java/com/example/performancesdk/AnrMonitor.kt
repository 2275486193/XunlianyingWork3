package com.example.performancesdk

import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal class AnrMonitor(
    private val config: Config,
    private val reporter: PerformanceReporter,
    private val sceneProvider: () -> String
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val running = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var tick: Long = 0L

    private val tickRunnable = Runnable {
        tick = System.currentTimeMillis()
    }

    fun start() {
        if (running.compareAndSet(false, true)) {
            Thread("AnrWatchdog") {
                while (running.get()) {
                    val before = tick
                    mainHandler.post(tickRunnable)
                    try {
                        Thread.sleep(config.anrThresholdMs)
                    } catch (_: InterruptedException) {
                    }
                    val after = tick
                    if (before == after) {
                        onAnrDetected()
                    }
                }
            }.start()
        }
    }

    fun stop() {
        running.set(false)
    }

    private fun onAnrDetected() {
        executor.execute {
            val scene = sceneProvider()
            val systemTrace = tryReadSystemAnrTrace()
            val data = AnrEventData(
                timestamp = System.currentTimeMillis(),
                allThreadTraces = systemTrace ?: TraceCollector.collectAllTraces(),
                isSystemAnr = systemTrace != null,
                scene = scene
            )
            reporter.onAnr(data)
        }
    }

    private fun tryReadSystemAnrTrace(): String? {
        return try {
            val f = File("/data/anr/traces.txt")
            if (f.exists() && f.canRead()) f.readText() else null
        } catch (_: Throwable) {
            null
        }
    }
}
