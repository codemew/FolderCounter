package com.codemew.foldercounter.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.codemew.foldercounter.tracking.TrackingController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The widget never refreshes on a timer (`updatePeriodMillis = 0`): the tracking service pushes
 * new numbers right after each fold, so the widget costs nothing while the phone is idle.
 */
class FoldWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        TrackingController.ensureRunning(context)
        val pending = goAsync()
        scope.launch {
            try {
                WidgetUpdater.update(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
