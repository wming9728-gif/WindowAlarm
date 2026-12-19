package cn.xmeverylucky.pane.ui

import androidx.compose.runtime.saveable.Saver
import cn.xmeverylucky.pane.data.alarmFromJsonString
import cn.xmeverylucky.pane.data.toJsonString
import cn.xmeverylucky.pane.domain.Alarm

/**
 * 供编辑页与首启引导页通过 rememberSaveable 持久化 Alarm 草稿，防止屏幕旋转或深浅色切换丢失用户输入。
 */
internal fun alarmDraftSaver(fallback: Alarm): Saver<Alarm, String> = Saver(
    save = { it.toJsonString() },
    restore = { raw -> alarmFromJsonString(raw) ?: fallback },
)
