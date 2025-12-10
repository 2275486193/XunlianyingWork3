package com.example.performancesdk

data class JankEventData(
    val timestamp: Long,
    val durationMs: Long,
    val stackTrace: String,
    val scene: String
)
