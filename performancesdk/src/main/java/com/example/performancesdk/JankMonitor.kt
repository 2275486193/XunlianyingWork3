package com.example.performancesdk

import android.view.Choreographer
import android.os.Looper
import android.os.SystemClock
import android.util.Printer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal class JankMonitor(
    private val config: Config,
    private val reporter: PerformanceReporter,
    private val sceneProvider: () -> String
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val running = AtomicBoolean(false)

    private var lastFrameTimeNs: Long = -1L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running.get()) return
            if (lastFrameTimeNs > 0) {
                val deltaNs = frameTimeNanos - lastFrameTimeNs
                val deltaMs = deltaNs / 1_000_000.0
                val jankFrames = kotlin.math.floor(deltaMs / 16.6).toInt() - 1
                if (jankFrames > 0 && deltaMs >= config.jankThresholdMs) {
                    captureJank(deltaMs.toLong())
                }
            }
            lastFrameTimeNs = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val looperPrinter = Printer { x ->
        if (!running.get()) return@Printer
        when {
            x.startsWith(">>>>>") -> {
                startMsgTs = SystemClock.uptimeMillis()
            }
            x.startsWith("<<<<<") -> {
                val end = SystemClock.uptimeMillis()
                val duration = end - startMsgTs
                if (duration >= config.jankThresholdMs) {
                    captureJank(duration)
                }
            }
        }
    }

    private var startMsgTs: Long = 0L

    fun start() {
        if (running.compareAndSet(false, true)) {
            Choreographer.getInstance().postFrameCallback(frameCallback)
            Looper.getMainLooper().setMessageLogging(looperPrinter)
        }
    }

    fun stop() {
        if (running.compareAndSet(true, false)) {
            Looper.getMainLooper().setMessageLogging(null)
        }
    }

    private fun captureJank(durationMs: Long) {
        executor.execute {
            val mainThread = Looper.getMainLooper().thread
            val trace = TraceCollector.collectStackTrace(mainThread)
            val scene = sceneProvider()
            val data = JankEventData(
                timestamp = System.currentTimeMillis(),
                durationMs = durationMs,
                stackTrace = trace,
                scene = scene
            )
            reporter.onJank(data)
        }
    }
}
