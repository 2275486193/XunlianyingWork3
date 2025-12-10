package com.example.performancesdk

data class Config(
    val jankThresholdMs: Long = 200,
    val anrThresholdMs: Long = 5000
)
