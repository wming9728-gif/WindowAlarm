package cn.xmeverylucky.pane.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.diag.DiagLog

/**
 * 接收系统 AlarmManager 倒计时到期广播与通知栏动作（停止提醒 / 再来一次），
 * 完全脱离 Activity/Compose 生命周期独立驱动倒计时引擎。
 */
class TimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = App.of(context)
        if (!app.settings.privacyAccepted.value) {
            DiagLog.log("Timer broadcast ignored ($action): privacy not accepted")
            app.timerController.cancelForPrivacyRevoke()
            return
        }
        when (action) {
            ACTION_TIMER_EXPIRED -> {
                val token = intent.getLongExtra(EXTRA_SESSION_TOKEN, -1L).takeIf { it > 0L }
                DiagLog.log("TimerReceiver fired token=${token ?: "none"}")
                TimerAlertService.acquireHandoffWakeLock(context)
                try {
                    val startedAlert = app.timerController.onScheduledTrigger(token)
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
                app.timerController.dismissFinished()
            }
            ACTION_TIMER_RESTART -> {
                DiagLog.log("TimerReceiver notification action: restart timer")
                app.timerController.restart()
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
