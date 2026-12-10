package cn.xmeverylucky.pane.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.ActionMode
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 不触发系统 ClipboardManager 预检的单行输入框。
 *
 * 背景：Jetpack Compose 的 BasicTextField 在点击/长按触发上下文菜单时，框架内部会调用
 * ClipboardManager.getPrimaryClipDescription() 判断是否显示“粘贴”按钮，会被部分应用商店的
 * 隐私检测引擎误报为“违规读取剪贴板”。此处通过禁用 ActionMode/长按菜单的原生 EditText 规避该调用，
 * 同时保留正常输入法（含输入法自带剪贴板快捷栏）体验。
 */
@Composable
internal fun PaneSingleLineInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentDescription: String,
    textColor: Color,
    placeholderColor: Color,
    cursorColor: Color,
    fontSize: TextUnit,
    placeholderFontSize: TextUnit = fontSize,
    modifier: Modifier = Modifier,
    inputType: Int = InputType.TYPE_CLASS_TEXT,
    maxLength: Int? = null,
    centerText: Boolean = false,
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val textColorArgb = textColor.toArgb()
    val cursorColorArgb = cursorColor.toArgb()
    val fontSizeSp = fontSize.value

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = if (centerText) Alignment.Center else Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontSize = placeholderFontSize,
                color = placeholderColor,
            )
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { context ->
                NoClipboardEditText(context).apply {
                    background = null
                    setPadding(0, 0, 0, 0)
                    includeFontPadding = false
                    gravity = if (centerText) Gravity.CENTER else Gravity.CENTER_VERTICAL
                    isSingleLine = true
                    maxLines = 1
                    this.inputType = inputType
                    if (maxLength != null) {
                        filters = arrayOf(InputFilter.LengthFilter(maxLength))
                    }
                    imeOptions = EditorInfo.IME_ACTION_DONE
                    this.contentDescription = contentDescription
                    setTextColor(textColorArgb)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
                    applyCursorColor(cursorColorArgb)
                    setText(value)
                    setSelection(value.length)

                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                        override fun afterTextChanged(s: Editable?) {
                            if (suppressWatcher) return
                            latestOnValueChange(s?.toString().orEmpty())
                        }
                    })
                }
            },
            update = { editText ->
                editText.contentDescription = contentDescription
                if (editText.currentTextColor != textColorArgb) {
                    editText.setTextColor(textColorArgb)
                }
                editText.applyCursorColor(cursorColorArgb)
                if (editText.text?.toString() != value) {
                    editText.suppressWatcher = true
                    editText.setText(value)
                    editText.setSelection(value.length)
                    editText.suppressWatcher = false
                }
            },
        )
    }
}

private class NoClipboardEditText(context: Context) : EditText(context) {
    var suppressWatcher: Boolean = false
    private var lastCursorColorArgb: Int = 0

    init {
        isLongClickable = false
        setTextIsSelectable(false)
    }

    fun applyCursorColor(colorArgb: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || lastCursorColorArgb == colorArgb) return
        lastCursorColorArgb = colorArgb
        val widthPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            2f,
            resources.displayMetrics,
        ).toInt().coerceAtLeast(1)
        textCursorDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setSize(widthPx, 0)
            setColor(colorArgb)
        }
    }

    // 拦截悬浮编辑菜单的创建，彻底避免系统 Editor 在构建菜单时调用 ClipboardManager.hasPrimaryClip()
    override fun startActionMode(callback: ActionMode.Callback?): ActionMode? = null
    override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? = null
    override fun onTextContextMenuItem(id: Int): Boolean = false
    override fun showContextMenu(): Boolean = false
    override fun showContextMenu(x: Float, y: Float): Boolean = false
    override fun performLongClick(): Boolean = true
}
