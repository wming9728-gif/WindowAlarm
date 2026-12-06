package cn.xmeverylucky.pane.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.region.withRegionLocale
import cn.xmeverylucky.pane.ui.permission.PermissionCoordinator
import cn.xmeverylucky.pane.ui.permission.PermissionSnapshot
import java.time.Instant

class MainActivity : ComponentActivity() {

    private val permissionSnapshotState = mutableStateOf(PermissionSnapshot())
    private val testRingScheduledAtState = mutableStateOf<Instant?>(null)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshPermissions() }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase.withRegionLocale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = App.of(this)
        applyPaneWindowBackground(this, app.settings.themeMode.value)
        setContent {
            val themeMode by app.settings.themeMode.collectAsState()
            val themeSeed by app.settings.themeSeed.collectAsState()
            val followSystemFont by app.settings.followSystemFont.collectAsState()
            GlassTheme(themeMode = themeMode, themeSeed = themeSeed, followSystemFont = followSystemFont) {
                PaneAppRoot(
                    activity = this,
                    app = app,
                    permissionSnapshot = permissionSnapshotState.value,
                    testRingScheduledAt = testRingScheduledAtState.value,
                    onUpdateTestRingScheduledAt = { testRingScheduledAtState.value = it },
                    onRequestNotificationPermission = ::requestNotificationPermission,
                    onRefreshPermissions = ::refreshPermissions,
                    onExitApp = { finishAffinity() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = App.of(this)
        if (app.settings.privacyAccepted.value) {
            refreshPermissions()
            testRingScheduledAtState.value = app.scheduler.scheduledLockScreenTestAt()
            app.scheduler.reconcileOnResume()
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
        permissionSnapshotState.value = PermissionCoordinator.inspect(this, App.of(this).scheduler)
    }
}
