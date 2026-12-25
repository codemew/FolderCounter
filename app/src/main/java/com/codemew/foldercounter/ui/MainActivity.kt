package com.codemew.foldercounter.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codemew.foldercounter.appearance.GlassLevels
import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.data.Prefs
import com.codemew.foldercounter.tracking.FoldDetector
import com.codemew.foldercounter.tracking.TrackingController
import com.codemew.foldercounter.ui.theme.FoldCounterTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.function.Consumer
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    /** Whether the compositor currently blurs what's behind our translucent window. */
    private var blurEnabled by mutableStateOf(true)
    private val blurListener = Consumer<Boolean> { blurEnabled = it }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        TrackingController.ensureRunning(this)
        val prefs = Prefs(this)
        // Before the first frame, so the window doesn't flash with the default blur.
        applyWindowGlass(prefs.appTransparency, prefs.frost)

        setContent {
            DashboardRoute(blurEnabled = blurEnabled, onWindowGlass = ::applyWindowGlass)
        }
    }

    /** The system side of the glass: how much the home screen behind the window is dimmed and blurred. */
    private fun applyWindowGlass(transparency: Float, frost: Float) {
        window.attributes = window.attributes.apply {
            dimAmount = GlassLevels.windowDim(transparency)
            blurBehindRadius = (GlassLevels.blurRadiusDp(frost) * resources.displayMetrics.density).roundToInt()
        }
    }

    override fun onStart() {
        super.onStart()
        windowManager.addCrossWindowBlurEnabledListener(mainExecutor, blurListener)
    }

    override fun onStop() {
        windowManager.removeCrossWindowBlurEnabledListener(blurListener)
        super.onStop()
    }
}

@Composable
private fun DashboardRoute(
    blurEnabled: Boolean,
    onWindowGlass: (transparency: Float, frost: Float) -> Unit,
    viewModel: DashboardViewModel = viewModel(),
) {
    val context = LocalContext.current
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val live by viewModel.live.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val prefs = remember { Prefs(context) }
    val hasHingeSensor = remember { FoldDetector.hasHingeSensor(context) }

    // Re-read permission / battery state whenever the user comes back from system settings.
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }
    val device = remember(resumes, hasHingeSensor) {
        DeviceStatus(
            hasHingeSensor = hasHingeSensor,
            batteryRestricted = !context.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(context.packageName),
            notificationsBlocked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        resumes++
        // Re-post the tracking notification now that it can be shown.
        if (granted) TrackingController.applyNotificationSetting(context)
    }
    // Ask for the notification permission once, unless notifications were switched off in the app.
    val askForNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !prefs.notificationPermissionAsked) {
            prefs.notificationPermissionAsked = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        if (settings.notificationsEnabled && device.notificationsBlocked) askForNotifications()
    }
    val currentDevice by rememberUpdatedState(device)

    LaunchedEffect(settings.appTransparency, settings.frost) {
        onWindowGlass(settings.appTransparency, settings.frost)
    }

    // A one-second clock for "unfolded for 4m 12s" and relative times.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    val actions = remember(viewModel) {
        DashboardActions(
            onTrackingChange = viewModel::setTracking,
            onNotificationsChange = { enabled ->
                viewModel.setNotifications(enabled)
                if (enabled && currentDevice.notificationsBlocked) askForNotifications()
            },
            onAppThemeChange = viewModel::setAppTheme,
            onWidgetThemeChange = viewModel::setWidgetTheme,
            onAppTransparencyChange = viewModel::previewAppTransparency,
            onFrostChange = viewModel::previewFrost,
            onWidgetTransparencyChange = viewModel::previewWidgetTransparency,
            onSliderReleased = viewModel::commitSliders,
            onFixBattery = {
                // One UI: App info > Battery > Unrestricted.
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
            onAllowNotifications = {
                // The runtime prompt was already shown once; after a denial the system settings page always works.
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            },
            onSetDay = viewModel::setDay,
            onDeleteDay = viewModel::deleteDay,
            onReset = viewModel::resetData,
        )
    }

    FoldCounterTheme(theme = settings.appTheme, transparency = settings.appTransparency) {
        DashboardScreen(
            stats = stats ?: DashboardStats.empty(LocalDate.now()),
            live = live,
            settings = settings,
            device = device,
            blurEnabled = blurEnabled,
            now = now,
            actions = actions,
        )
    }
}
