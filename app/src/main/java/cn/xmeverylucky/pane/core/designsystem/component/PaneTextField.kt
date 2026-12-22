package cn.xmeverylucky.pane.core.designsystem.component

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline

/**
 * 禁用上下文工具栏与剪贴板预检的空实现：
 * 规避 Compose TextField 在点击/长按弹出悬浮菜单时主动读取系统 ClipboardManager，
 * 防止应用商店隐私检测将其误报为“后台/违规读取剪贴板”。
 */
private object NoOpTextToolbar : TextToolbar {
    override val status: TextToolbarStatus = TextToolbarStatus.Hidden

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) = Unit

    override fun hide() = Unit
}

private object NoOpClipboard : Clipboard {
    override suspend fun getClipEntry(): ClipEntry? = null
    override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
    override val nativeClipboard: ClipboardManager
        get() = throw UnsupportedOperationException("Clipboard preflight disabled for privacy compliance")
}

@Composable
fun PaneSingleLineTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    shape: Shape = cardShape(14.dp),
    fontSize: TextUnit = 15.sp,
    placeholderFontSize: TextUnit = fontSize,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    maxLength: Int? = null,
    centerText: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = scheme.paneOutlineHairline
    CompositionLocalProvider(
        LocalTextToolbar provides NoOpTextToolbar,
        LocalClipboard provides NoOpClipboard,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { raw ->
                val filtered = if (maxLength != null) raw.take(maxLength) else raw
                onValueChange(filtered)
            },
            modifier = modifier.semantics { this.contentDescription = contentDescription },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = fontSize,
                color = scheme.onSurface,
                textAlign = if (centerText) TextAlign.Center else TextAlign.Start,
            ),
            placeholder = {
                Text(
                    text = placeholder,
                    fontSize = placeholderFontSize,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                    textAlign = if (centerText) TextAlign.Center else TextAlign.Start,
                )
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = scheme.surfaceContainerHigh,
                unfocusedContainerColor = scheme.surfaceContainerHigh,
                focusedBorderColor = scheme.primary,
                unfocusedBorderColor = borderColor,
                cursorColor = scheme.primary,
            ),
        )
    }
}

/**
 * 紧凑居中单行输入框（适用于时间数字输入等固定窄容器场景），同样隔离上下文菜单与剪贴板预检。
 */
@Composable
fun PaneCompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 32.sp,
    keyboardType: KeyboardType = KeyboardType.Number,
    maxLength: Int? = null,
) {
    val scheme = MaterialTheme.colorScheme
    CompositionLocalProvider(
        LocalTextToolbar provides NoOpTextToolbar,
        LocalClipboard provides NoOpClipboard,
    ) {
        BasicTextField(
            value = value,
            onValueChange = { raw ->
                val filtered = if (maxLength != null) raw.take(maxLength) else raw
                onValueChange(filtered)
            },
            modifier = modifier
                .fillMaxWidth()
                .semantics { this.contentDescription = contentDescription },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = fontSize,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = ImeAction.Done,
            ),
            cursorBrush = SolidColor(scheme.primary),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = fontSize,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                            textAlign = TextAlign.Center,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}
