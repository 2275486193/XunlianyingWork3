package com.example.performancesdk

data class AnrEventData(
    val timestamp: Long,
    val allThreadTraces: String,
    val isSystemAnr: Boolean,
    val scene: String
)
