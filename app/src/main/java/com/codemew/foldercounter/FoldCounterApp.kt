package com.codemew.foldercounter

import android.app.Application
import com.codemew.foldercounter.tracking.TrackingNotification

class FoldCounterApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TrackingNotification.createChannel(this)
    }
}
