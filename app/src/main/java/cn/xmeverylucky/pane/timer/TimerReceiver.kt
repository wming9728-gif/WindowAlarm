package cn.xmeverylucky.pane.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.diag.DiagLog
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class TimerReceiver : BroadcastReceiver() {

    @Inject lateinit var settings: AppSettings
    @Inject lateinit var timerController: TimerController

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (!settings.privacyAccepted.value) {
            DiagLog.log("Timer broadcast ignored ($action): privacy not accepted")
            timerController.cancelForPrivacyRevoke()
            return
        }
        when (action) {
            ACTION_TIMER_EXPIRED -> {
                val token = intent.getLongExtra(EXTRA_SESSION_TOKEN, -1L).takeIf { it > 0L }
                DiagLog.log("TimerReceiver fired token=${token ?: "none"}")
                TimerAlertService.acquireHandoffWakeLock(context)
                try {
                    val startedAlert = timerController.onScheduledTrigger(token)
                    if (!startedAlert) {
                        TimerAlertService.releaseHandoffWakeLock()
                    }
                } catch (e: RuntimeException) {
                    TimerAlertService.releaseHandoffWakeLock()
                    DiagLog.error("TimerReceiver failed to handle expiry", e)
                    throw e
                }
            }
            ACTION_TIMER_STOP_ALERT -> {
                DiagLog.log("TimerReceiver notification action: stop alert")
                timerController.dismissFinished()
            }
            ACTION_TIMER_RESTART -> {
                DiagLog.log("TimerReceiver notification action: restart timer")
                timerController.restart()
            }
        }
    }

    companion object {
        const val ACTION_TIMER_EXPIRED = "cn.xmeverylucky.pane.TIMER_EXPIRED"
        const val ACTION_TIMER_STOP_ALERT = "cn.xmeverylucky.pane.TIMER_STOP_ALERT"
        const val ACTION_TIMER_RESTART = "cn.xmeverylucky.pane.TIMER_RESTART"
        const val EXTRA_SESSION_TOKEN = "session_token"
    }
}
