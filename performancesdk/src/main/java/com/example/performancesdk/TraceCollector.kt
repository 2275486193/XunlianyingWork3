package com.example.performancesdk

import android.os.Looper

object TraceCollector {
    fun collectStackTrace(thread: Thread): String {
        val sb = StringBuilder()
        sb.append("Thread: ").append(thread.name)
            .append(" (state=").append(thread.state).append(")\n")
        for (e in thread.stackTrace) {
            sb.append("    at ").append(e.className)
                .append(".").append(e.methodName)
                .append("(")
                .append(e.fileName ?: "Unknown")
                .append(":")
                .append(e.lineNumber)
                .append(")\n")
        }
        return sb.toString()
    }

    fun collectAllTraces(): String {
        val all = Thread.getAllStackTraces()
        val sb = StringBuilder()
        all.forEach { (thread, trace) ->
            sb.append("Thread: ").append(thread.name)
                .append(" (state=").append(thread.state).append(")\n")
            trace.forEach { e ->
                sb.append("    at ").append(e.className)
                    .append(".").append(e.methodName)
                    .append("(")
                    .append(e.fileName ?: "Unknown")
                    .append(":")
                    .append(e.lineNumber)
                    .append(")\n")
            }
            sb.append("\n")
        }
        // Ensure main thread trace appears even if Thread.getAllStackTraces misses it
        val main = Looper.getMainLooper().thread
        if (!all.containsKey(main)) {
            sb.append(collectStackTrace(main))
        }
        return sb.toString()
    }
}
