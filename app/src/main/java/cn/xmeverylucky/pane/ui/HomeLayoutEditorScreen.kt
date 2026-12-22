package cn.xmeverylucky.pane.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LocalPaneSnackbarHost
import cn.xmeverylucky.pane.core.designsystem.component.PaneSubTopBar
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.fadeTopEdge
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.component.showPaneSnackbar
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.data.HomeContentWidget
import cn.xmeverylucky.pane.data.HomeLayoutConfig
import sh.calvin.reorderable.ReorderableColumn

@Composable
fun HomeLayoutEditorScreen(
    initialConfig: HomeLayoutConfig,
    nextAlarmSummary: String,
    onCancel: () -> Unit,
    onSave: (HomeLayoutConfig) -> Boolean,
) {
    val snackbarHost = LocalPaneSnackbarHost.current
    val scope = rememberCoroutineScope()
    val saveFailedMsg = stringResource(R.string.layout_editor_save_failed)

    var showNextAlarm by rememberSaveable { mutableStateOf(initialConfig.showNextAlarm) }
    var encodedContent by rememberSaveable {
        mutableStateOf(HomeLayoutConfig.encodeContentWidgets(initialConfig.contentWidgets))
    }

    val draft = remember(showNextAlarm, encodedContent) {
        HomeLayoutConfig(
            showNextAlarm = showNextAlarm,
            contentWidgets = HomeLayoutConfig.decodeContentWidgets(encodedContent),
        )
    }

    fun updateDraft(next: HomeLayoutConfig) {
        showNextAlarm = next.showNextAlarm
        encodedContent = HomeLayoutConfig.encodeContentWidgets(next.contentWidgets)
    }

    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val scheme = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets),
        ) {
            PaneSubTopBar(
                title = stringResource(R.string.layout_editor_title),
                onBack = onCancel,
                trailing = {
                    TextButton(
                        onClick = {
                            if (!onSave(draft)) {
                                showPaneSnackbar(snackbarHost, scope, saveFailedMsg)
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.layout_editor_done),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                    }
                },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .fadeTopEdge(enabled = scrollState.canScrollBackward)
                    .verticalScroll(scrollState)
                    .padding(start = 12.dp, top = 16.dp, end = 12.dp, bottom = 24.dp),
            ) {
                SectionHeading(stringResource(R.string.layout_editor_section_top))
                Spacer(Modifier.height(8.dp))
                if (draft.showNextAlarm) {
                    val widgetTitle = stringResource(R.string.layout_editor_widget_next_alarm)
                    val removeA11y = stringResource(R.string.layout_editor_remove_a11y_format, widgetTitle)
                    PaneTonalCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = cardShape(16.dp),
                        fill = scheme.paneCardFill,
                        contentPadding = PaddingValues(start = 4.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RowIconButton(
                                iconRes = PaneIcons.CircleMinus,
                                contentDescription = removeA11y,
                                onClick = { updateDraft(draft.hideNextAlarm()) },
                            )
                            Text(
                                text = widgetTitle,
                                modifier = Modifier.weight(1f).padding(start = 4.dp, end = 12.dp),
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = nextAlarmSummary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    SectionEmptyText(stringResource(R.string.layout_editor_empty_top))
                }

                Spacer(Modifier.height(20.dp))

                val visibleContent = draft.visibleContentWidgets()
                SectionHeading(stringResource(R.string.layout_editor_section_content))
                Spacer(Modifier.height(8.dp))
                if (visibleContent.isEmpty()) {
                    SectionEmptyText(stringResource(R.string.layout_editor_empty_content))
                } else {
                    val canReorder = visibleContent.size >= 2
                    val moveUpLabel = stringResource(R.string.layout_editor_move_up)
                    val moveDownLabel = stringResource(R.string.layout_editor_move_down)

                    ReorderableColumn(
                        list = visibleContent,
                        onSettle = { fromIndex, toIndex ->
                            val fromWidget = visibleContent.getOrNull(fromIndex) ?: return@ReorderableColumn
                            val toWidget = visibleContent.getOrNull(toIndex) ?: return@ReorderableColumn
                            val realFrom = draft.contentWidgets.indexOf(fromWidget)
                            val realTo = draft.contentWidgets.indexOf(toWidget)
                            if (realFrom >= 0 && realTo >= 0 && realFrom != realTo) {
                                updateDraft(draft.moveContentWidget(realFrom, realTo))
                            }
                        },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) { index, widget, isDragging ->
                        key(widget.storageId) {
                            ReorderableItem {
                                val widgetTitle = contentWidgetTitle(widget)
                                val removeA11y = stringResource(R.string.layout_editor_remove_a11y_format, widgetTitle)
                                val dragA11y = stringResource(R.string.layout_editor_drag_a11y_format, widgetTitle)
                                val elevation by animateDpAsState(if (isDragging) 6.dp else 0.dp, label = "reorderElev")
                                val rowA11yActions = buildList {
                                    if (canReorder && index > 0) {
                                        add(
                                            CustomAccessibilityAction(moveUpLabel) {
                                                val realIdx = draft.contentWidgets.indexOf(widget)
                                                if (realIdx > 0) updateDraft(draft.moveContentWidget(realIdx, realIdx - 1))
                                                true
                                            },
                                        )
                                    }
                                    if (canReorder && index < visibleContent.lastIndex) {
                                        add(
                                            CustomAccessibilityAction(moveDownLabel) {
                                                val realIdx = draft.contentWidgets.indexOf(widget)
                                                if (realIdx in 0 until draft.contentWidgets.lastIndex) {
                                                    updateDraft(draft.moveContentWidget(realIdx, realIdx + 1))
                                                }
                                                true
                                            },
                                        )
                                    }
                                }

                                PaneTonalCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .shadow(elevation, cardShape(16.dp))
                                        .semantics { customActions = rowA11yActions },
                                    shape = cardShape(16.dp),
                                    fill = scheme.paneCardFill,
                                    rim = if (isDragging) 1f else 0.85f,
                                    contentPadding = PaddingValues(start = 4.dp, end = if (canReorder) 4.dp else 16.dp, top = 2.dp, bottom = 2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RowIconButton(
                                            iconRes = PaneIcons.CircleMinus,
                                            contentDescription = removeA11y,
                                            onClick = { updateDraft(draft.removeContentWidget(widget)) },
                                        )
                                        Text(
                                            text = widgetTitle,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(start = 4.dp, end = 8.dp),
                                            fontSize = 16.sp,
                                            lineHeight = 22.sp,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (canReorder) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .draggableHandle()
                                                    .semantics { contentDescription = dragA11y },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    painter = painterResource(PaneIcons.GripVertical),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                    tint = scheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                SectionHeading(stringResource(R.string.layout_editor_section_library))
                Spacer(Modifier.height(8.dp))
                if (draft.isLibraryEmpty) {
                    PaneTonalCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = cardShape(16.dp),
                        fill = scheme.paneCardFill,
                        rim = 0.6f,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.layout_editor_empty_library),
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (draft.libraryHasNextAlarm) {
                            LibraryWidgetRow(
                                title = stringResource(R.string.layout_editor_widget_next_alarm),
                                description = stringResource(R.string.layout_editor_widget_next_alarm_desc),
                                onAdd = { updateDraft(draft.showNextAlarm()) },
                            )
                        }
                        draft.libraryContentWidgets.forEach { widget ->
                            LibraryWidgetRow(
                                title = contentWidgetTitle(widget),
                                description = contentWidgetDescription(widget),
                                onAdd = { updateDraft(draft.addContentWidget(widget)) },
                            )
                        }
                    }
                }

                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(horizontal = 8.dp),
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SectionEmptyText(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LibraryWidgetRow(
    title: String,
    description: String,
    onAdd: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val addA11y = stringResource(R.string.layout_editor_add_a11y_format, title)
    PaneTonalCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp),
        shape = cardShape(16.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = description,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RowIconButton(
                iconRes = PaneIcons.CirclePlus,
                contentDescription = addA11y,
                onClick = onAdd,
            )
        }
    }
}

@Composable
private fun RowIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .alpha(if (pressed) 0.55f else 1f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun contentWidgetTitle(widget: HomeContentWidget): String = when (widget) {
    HomeContentWidget.ALARM_LIST -> stringResource(R.string.layout_editor_widget_alarm_list)
    HomeContentWidget.RELIABILITY -> stringResource(R.string.layout_editor_widget_reliability)
    HomeContentWidget.QUICK_NAP -> stringResource(R.string.layout_editor_widget_quick_nap)
    HomeContentWidget.SLEEP_DURATION -> stringResource(R.string.layout_editor_widget_sleep_duration)
    HomeContentWidget.TOMORROW_HOLIDAY -> stringResource(R.string.layout_editor_widget_tomorrow_holiday)
    HomeContentWidget.TRAVEL_TIMEZONE -> stringResource(R.string.layout_editor_widget_travel_timezone)
}

@Composable
private fun contentWidgetDescription(widget: HomeContentWidget): String = when (widget) {
    HomeContentWidget.ALARM_LIST -> stringResource(R.string.layout_editor_widget_alarm_list_desc)
    HomeContentWidget.RELIABILITY -> stringResource(R.string.layout_editor_widget_reliability_desc)
    HomeContentWidget.QUICK_NAP -> stringResource(R.string.layout_editor_widget_quick_nap_desc)
    HomeContentWidget.SLEEP_DURATION -> stringResource(R.string.layout_editor_widget_sleep_duration_desc)
    HomeContentWidget.TOMORROW_HOLIDAY -> stringResource(R.string.layout_editor_widget_tomorrow_holiday_desc)
    HomeContentWidget.TRAVEL_TIMEZONE -> stringResource(R.string.layout_editor_widget_travel_timezone_desc)
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun HomeLayoutEditorPreview() {
    PaneTheme {
        HomeLayoutEditorScreen(
            initialConfig = HomeLayoutConfig.DEFAULT,
            nextAlarmSummary = "明天 07:00",
            onCancel = {},
            onSave = { true },
        )
    }
}
