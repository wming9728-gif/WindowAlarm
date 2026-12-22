package cn.xmeverylucky.pane.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.applyPaneWindowBackground
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.region.withRegionLocale
import cn.xmeverylucky.pane.scheduler.AlarmScheduler
import cn.xmeverylucky.pane.timer.TimerController
import cn.xmeverylucky.pane.ui.permission.PermissionCoordinator
import cn.xmeverylucky.pane.ui.permission.PermissionSnapshot
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settings: AppSettings
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var timerController: TimerController

    private val permissionSnapshotState = mutableStateOf(PermissionSnapshot())
    private val testRingScheduledAtState = mutableStateOf<Instant?>(null)
    private val pendingRouteState = mutableStateOf<String?>(null)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshPermissions() }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withRegionLocale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeRouteIntent(intent)
        applyPaneWindowBackground(this, settings.themeMode.value)
        setContent {
            val themeMode by settings.themeMode.collectAsStateWithLifecycle()
            val themeSeed by settings.themeSeed.collectAsStateWithLifecycle()
            val followSystemFont by settings.followSystemFont.collectAsStateWithLifecycle()
            PaneTheme(themeMode = themeMode, themeSeed = themeSeed, followSystemFont = followSystemFont) {
                PaneAppRoot(
                    activity = this,
                    permissionSnapshot = permissionSnapshotState.value,
                    testRingScheduledAt = testRingScheduledAtState.value,
                    pendingRoute = pendingRouteState.value,
                    onConsumePendingRoute = { pendingRouteState.value = null },
                    onUpdateTestRingScheduledAt = { testRingScheduledAtState.value = it },
                    onRequestNotificationPermission = ::requestNotificationPermission,
                    onRefreshPermissions = ::refreshPermissions,
                    onExitApp = { finishAffinity() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeRouteIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (settings.privacyAccepted.value) {
            refreshPermissions()
            testRingScheduledAtState.value = scheduler.scheduledLockScreenTestAt()
            scheduler.reconcileOnResume()
            timerController.reconcile("resume")
        }
    }

    private fun consumeRouteIntent(intent: Intent?) {
        val route = intent?.getStringExtra(App.EXTRA_INITIAL_ROUTE)
        if (!route.isNullOrBlank()) {
            pendingRouteState.value = route
            intent.removeExtra(App.EXTRA_INITIAL_ROUTE)
        }
    }

    private fun requestNotificationPermission() {
        PermissionCoordinator.requestNotificationPermission(
            activity = this,
            launcher = notificationPermission,
            batteryIgnoring = permissionSnapshotState.value.batteryIgnoring,
            onAlreadyGranted = ::refreshPermissions,
        )
    }

    private fun refreshPermissions() {
        permissionSnapshotState.value = PermissionCoordinator.inspect(this, scheduler)
    }
}
