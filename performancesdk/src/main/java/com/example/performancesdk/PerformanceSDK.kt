package com.example.performancesdk

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.concurrent.atomic.AtomicReference

object PerformanceSDK {
    private lateinit var application: Application
    private lateinit var config: Config
    private lateinit var reporter: PerformanceReporter

    private lateinit var jankMonitor: JankMonitor
    private lateinit var anrMonitor: AnrMonitor

    private val currentScene = AtomicReference("")

    fun init(application: Application, config: Config, reporter: PerformanceReporter) {
        this.application = application
        this.config = config
        this.reporter = reporter

        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                currentScene.set(activity::class.java.simpleName)
            }
            override fun onActivityPaused(activity: Activity) { }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) { }
            override fun onActivityStarted(activity: Activity) { }
            override fun onActivityStopped(activity: Activity) { }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) { }
            override fun onActivityDestroyed(activity: Activity) { }
        })

        jankMonitor = JankMonitor(config, reporter) { currentScene.get() }
        anrMonitor = AnrMonitor(config, reporter) { currentScene.get() }
        jankMonitor.start()
        anrMonitor.start()
    }

    fun stop() {
        if (::jankMonitor.isInitialized) jankMonitor.stop()
        if (::anrMonitor.isInitialized) anrMonitor.stop()
    }
}
