package com.example.performancesdk

interface PerformanceReporter {
    fun onJank(data: JankEventData)
    fun onAnr(data: AnrEventData)
}
