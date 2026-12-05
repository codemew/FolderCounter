package com.codemew.foldercounter.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.codemew.foldercounter.R
import com.codemew.foldercounter.data.FoldRepository
import com.codemew.foldercounter.data.Prefs
import com.codemew.foldercounter.data.Totals
import com.codemew.foldercounter.data.startMillis
import com.codemew.foldercounter.ui.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId

/** Builds and pushes the widget's RemoteViews. Cheap enough to call after every fold. */
object WidgetUpdater {

    private data class WidgetData(
        val totals: Totals,
        val today: Totals,
        val folded: Boolean?,
        val tracking: Boolean,
        val opacity: Float,
    )

    suspend fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, FoldWidgetProvider::class.java))
        if (ids.isNotEmpty()) update(context, manager, ids)
    }

    suspend fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = withContext(Dispatchers.IO) { buildViews(context, load(context)) }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    private fun load(context: Context): WidgetData {
        val repository = FoldRepository.get(context)
        val prefs = Prefs(context)
        val zone = ZoneId.systemDefault()
        return WidgetData(
            totals = repository.totals(),
            today = repository.countsSince(LocalDate.now(zone).startMillis(zone)),
            folded = prefs.lastFolded,
            tracking = prefs.trackingEnabled,
            opacity = prefs.widgetOpacity,
        )
    }

    /**
     * One RemoteViews per size bucket; the launcher picks the closest layout that fits whenever
     * the widget is resized, without waking the app.
     */
    private fun buildViews(context: Context, data: WidgetData): RemoteViews = RemoteViews(
        mapOf(
            SizeF(100f, 100f) to layout(context, R.layout.widget_small, data),
            SizeF(110f, 40f) to layout(context, R.layout.widget_strip, data),
            SizeF(180f, 118f) to layout(context, R.layout.widget_wide, data),
        )
    )

    private fun layout(context: Context, @LayoutRes id: Int, data: WidgetData): RemoteViews {
        val format = NumberFormat.getIntegerInstance()
        val folds = format.format(data.totals.folds)
        val unfolds = format.format(data.totals.unfolds)

        return RemoteViews(context.packageName, id).apply {
            // Views missing from a given layout are simply skipped by RemoteViews.
            setTextViewText(R.id.folds_value, folds)
            setTextViewText(R.id.unfolds_value, unfolds)
            val res = context.resources
            setTextViewText(
                R.id.unfolds_small,
                res.getQuantityString(R.plurals.count_unfolds, data.totals.unfolds, unfolds),
            )
            setTextViewText(
                R.id.today_small,
                context.getString(R.string.widget_today_small, format.format(data.today.folds)),
            )
            setTextViewText(
                R.id.today_text,
                context.getString(
                    R.string.widget_today,
                    res.getQuantityString(R.plurals.count_folds, data.today.folds, format.format(data.today.folds)),
                    res.getQuantityString(R.plurals.count_unfolds, data.today.unfolds, format.format(data.today.unfolds)),
                ),
            )

            val (stateText, stateColor) = when {
                !data.tracking -> R.string.paused to 0xFF8A8FA3.toInt()
                data.folded == true -> R.string.state_folded to context.getColor(R.color.fold_accent)
                data.folded == false -> R.string.state_unfolded to context.getColor(R.color.unfold_accent)
                else -> R.string.state_unknown to 0xFF8A8FA3.toInt()
            }
            setTextViewText(R.id.state_text, context.getString(stateText))
            setInt(R.id.state_dot, "setColorFilter", stateColor)

            setInt(R.id.widget_bg, "setImageAlpha", (data.opacity * 255).toInt().coerceIn(0, 255))
            setOnClickPendingIntent(android.R.id.background, openApp(context))
        }
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
