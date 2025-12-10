package com.example.w3

import android.app.Application
import android.util.Log
import com.example.performancesdk.*

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        PerformanceSDK.init(
            application = this,
            config = Config(),
            reporter = object : PerformanceReporter {
                override fun onJank(data: JankEventData) {
                    Log.i("PerformanceSDK", "Jank: duration=${data.durationMs}ms scene=${data.scene}\n${data.stackTrace}")
                }
                override fun onAnr(data: AnrEventData) {
                    Log.e("PerformanceSDK", "ANR: system=${data.isSystemAnr} scene=${data.scene}\n${data.allThreadTraces}")
                }
            }
        )
    }
}
