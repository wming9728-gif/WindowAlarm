package cn.xmeverylucky.pane.ui

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LocalPaneSnackbarHost
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.showPaneSnackbar
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.di.paneEntryPoint
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.ring.RingService

@Composable
fun DiagnosticsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val snackbarHost = LocalPaneSnackbarHost.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf(buildReport(context)) }
    var copied by remember { mutableStateOf(false) }
    val clipLabel = stringResource(R.string.diag_title)
    val copiedMsg = stringResource(R.string.diag_copied)
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = cardShape(24.dp),
        containerColor = scheme.paneCardFill,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurface,
        title = { Text(stringResource(R.string.diag_title), fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) },
        text = {
            SelectionContainer {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    Text(report, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(clipLabel, report))
                copied = true
                showPaneSnackbar(snackbarHost, scope, copiedMsg)
            }) { Text(if (copied) copiedMsg else stringResource(R.string.diag_copy)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    DiagLog.clear()
                    report = buildReport(context)
                }) { Text(stringResource(R.string.diag_clear), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
            }
        },
    )
}

private fun buildReport(context: Context): String {
    val scheduler = context.paneEntryPoint().alarmScheduler()
    val nm = context.getSystemService(NotificationManager::class.java)
    val status = listOf(
        "Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "Exact alarm: ${scheduler.canScheduleExact()}",
        "Notifications: ${nm.areNotificationsEnabled()}",
        "Full screen intent: ${Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent()}",
        "Ring channel importance: ${RingService.ringChannelImportance(context)} (4 = HIGH)",
        "Lock screen popup failed: ${RingService.lockScreenPopupFailed(context)}",
        "Ignoring battery opt: ${context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)}",
        "Boot broadcast blocked: ${scheduler.bootBroadcastBlocked()}",
        DiagLog.nextAlarmClock(context.getSystemService(AlarmManager::class.java)),
    )
    val entries = mutableListOf<String>()
    DiagLog.read().trimEnd().lines().filter { it.isNotEmpty() }.forEach { line ->
        if (line.startsWith("    ") && entries.isNotEmpty()) entries[entries.lastIndex] += "\n" + line else entries += line
    }
    val log = entries.reversed().joinToString("\n").ifBlank { "(empty)" }
    return status.joinToString("\n") + "\n\n-- Log (newest first) --\n" + log
}
