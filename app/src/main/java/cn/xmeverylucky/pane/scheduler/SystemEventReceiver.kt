package cn.xmeverylucky.pane.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.timer.TimerController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SystemEventReceiver : BroadcastReceiver() {

    @Inject lateinit var settings: AppSettings
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var timerController: TimerController

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in ALLOWED_ACTIONS) return
        if (action in BOOT_ACTIONS) scheduler.markBootBroadcastReceived()
        if (!settings.privacyAccepted.value) return
        DiagLog.log("Received system event $action")
        val reason = action.substringAfterLast('.')
        scheduler.rescheduleAll(reason)
        timerController.reconcile(reason)
    }

    private companion object {
        val BOOT_ACTIONS = setOf(
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )
        val ALLOWED_ACTIONS = BOOT_ACTIONS + setOf(
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
