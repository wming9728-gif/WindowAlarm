package cn.xmeverylucky.pane.core.designsystem.component

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 统一的 UI 消息提示分发通道，取代各页面散落的裸 Toast 调用。
 */
val LocalPaneSnackbarHost = staticCompositionLocalOf<SnackbarHostState?> { null }

fun showPaneSnackbar(
    hostState: SnackbarHostState?,
    scope: CoroutineScope,
    message: String,
    duration: SnackbarDuration = SnackbarDuration.Short,
) {
    val host = hostState ?: return
    scope.launch {
        host.currentSnackbarData?.dismiss()
        host.showSnackbar(message = message, duration = duration)
    }
}
