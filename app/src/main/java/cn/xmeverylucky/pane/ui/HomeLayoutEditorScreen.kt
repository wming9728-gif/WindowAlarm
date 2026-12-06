package cn.xmeverylucky.pane.ui

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.zIndex
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.HomeContentWidget
import cn.xmeverylucky.pane.data.HomeLayoutConfig
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private val LayoutEditorTopBarHeight = 56.dp

@Composable
fun HomeLayoutEditorScreen(
    initialConfig: HomeLayoutConfig,
    nextAlarmSummary: String,
    onCancel: () -> Unit,
    onSave: (HomeLayoutConfig) -> Boolean,
) {
    val context = LocalContext.current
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

    val backgroundLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    var draggedWidget by remember { mutableStateOf<HomeContentWidget?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val defaultRowStepPx = with(density) { 54.dp.toPx() }
    val currentDraft by rememberUpdatedState(draft)

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(ListGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(topInsets),
            ) {
                LayoutEditorTopBar(
                    onCancel = onCancel,
                    onDone = {
                        if (!onSave(draft)) {
                            Toast.makeText(context, saveFailedMsg, Toast.LENGTH_SHORT).show()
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
                    // 1. 首页顶部
                    SectionHeading(stringResource(R.string.layout_editor_section_top))
                    Spacer(Modifier.height(8.dp))
                    if (draft.showNextAlarm) {
                        val widgetTitle = stringResource(R.string.layout_editor_widget_next_alarm)
                        val removeA11y = stringResource(R.string.layout_editor_remove_a11y_format, widgetTitle)
                        GlassLightCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            shape = cardShape(16.dp),
                            fill = Glass.LayoutRowFill,
                            contentPadding = PaddingValues(start = 4.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RowIconButton(
                                    icon = GlassIcons.CircleMinus,
                                    contentDescription = removeA11y,
                                    onClick = { updateDraft(draft.hideNextAlarm()) },
                                )
                                Text(
                                    text = widgetTitle,
                                    modifier = Modifier.weight(1f).padding(start = 4.dp, end = 12.dp),
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                    color = Glass.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = nextAlarmSummary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = Glass.InkSoft,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        SectionEmptyText(stringResource(R.string.layout_editor_empty_top))
                    }

                    Spacer(Modifier.height(20.dp))

                    // 2. 首页内容
                    val visibleContent = draft.visibleContentWidgets()
                    SectionHeading(stringResource(R.string.layout_editor_section_content))
                    Spacer(Modifier.height(8.dp))
                    if (visibleContent.isEmpty()) {
                        SectionEmptyText(stringResource(R.string.layout_editor_empty_content))
                    } else {
                        val canReorder = visibleContent.size >= 2
                        val moveUpLabel = stringResource(R.string.layout_editor_move_up)
                        val moveDownLabel = stringResource(R.string.layout_editor_move_down)

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            visibleContent.forEachIndexed { index, widget ->
                                key(widget.storageId) {
                                    val widgetTitle = contentWidgetTitle(widget)
                                    val removeA11y = stringResource(R.string.layout_editor_remove_a11y_format, widgetTitle)
                                    val dragA11y = stringResource(R.string.layout_editor_drag_a11y_format, widgetTitle)
                                    val isDragging = draggedWidget == widget
                                    val dragAlpha by animateFloatAsState(
                                        targetValue = if (isDragging) 0.94f else 1f,
                                        animationSpec = tween(durationMillis = 120),
                                        label = "dragAlpha",
                                    )
                                    val rowA11yActions = buildList {
                                        if (canReorder && index > 0) {
                                            add(
                                                CustomAccessibilityAction(moveUpLabel) {
                                                    updateDraft(currentDraft.moveContentWidget(index, index - 1))
                                                    true
                                                },
                                            )
                                        }
                                        if (canReorder && index < draft.contentWidgets.lastIndex) {
                                            add(
                                                CustomAccessibilityAction(moveDownLabel) {
                                                    updateDraft(currentDraft.moveContentWidget(index, index + 1))
                                                    true
                                                },
                                            )
                                        }
                                    }

                                    GlassLightCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .zIndex(if (isDragging) 2f else 0f)
                                            .onSizeChanged { size ->
                                                if (size.height > 0) rowHeightPx = size.height.toFloat()
                                            }
                                            .graphicsLayer {
                                                translationY = if (isDragging) dragOffsetY else 0f
                                                alpha = dragAlpha
                                            }
                                            .semantics { customActions = rowA11yActions },
                                        shape = cardShape(16.dp),
                                        fill = if (isDragging) Glass.HomeCardOnFill else Glass.LayoutRowFill,
                                        rim = if (isDragging) 1f else 0.85f,
                                        contentPadding = PaddingValues(start = 4.dp, end = if (canReorder) 4.dp else 16.dp, top = 2.dp, bottom = 2.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RowIconButton(
                                                icon = GlassIcons.CircleMinus,
                                                contentDescription = removeA11y,
                                                onClick = { updateDraft(currentDraft.removeContentWidget(widget)) },
                                            )
                                            Text(
                                                text = widgetTitle,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 4.dp, end = 8.dp),
                                                fontSize = 16.sp,
                                                lineHeight = 22.sp,
                                                color = Glass.Ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (canReorder) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .semantics { contentDescription = dragA11y }
                                                        .pointerInput(widget) {
                                                            detectVerticalDragGestures(
                                                                onDragStart = {
                                                                    draggedWidget = widget
                                                                    dragOffsetY = 0f
                                                                },
                                                                onDragEnd = {
                                                                    draggedWidget = null
                                                                    dragOffsetY = 0f
                                                                },
                                                                onDragCancel = {
                                                                    draggedWidget = null
                                                                    dragOffsetY = 0f
                                                                },
                                                                onVerticalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    dragOffsetY += dragAmount
                                                                    val step = if (rowHeightPx > 0f) rowHeightPx else defaultRowStepPx
                                                                    val threshold = step * 0.55f
                                                                    val curIndex = currentDraft.contentWidgets.indexOf(widget)
                                                                    if (curIndex >= 0) {
                                                                        if (dragOffsetY > threshold && curIndex < currentDraft.contentWidgets.lastIndex) {
                                                                            updateDraft(currentDraft.moveContentWidget(curIndex, curIndex + 1))
                                                                            dragOffsetY -= step
                                                                        } else if (dragOffsetY < -threshold && curIndex > 0) {
                                                                            updateDraft(currentDraft.moveContentWidget(curIndex, curIndex - 1))
                                                                            dragOffsetY += step
                                                                        }
                                                                    }
                                                                },
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = GlassIcons.GripVertical,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(20.dp),
                                                        tint = Glass.InkSoft,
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

                    // 3. 组件库
                    SectionHeading(stringResource(R.string.layout_editor_section_library))
                    Spacer(Modifier.height(8.dp))
                    if (draft.isLibraryEmpty) {
                        GlassLightCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = cardShape(16.dp),
                            fill = Glass.LayoutRowFill,
                            rim = 0.6f,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.layout_editor_empty_library),
                                modifier = Modifier.fillMaxWidth(),
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = Glass.InkSoft,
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
}

@Composable
private fun LayoutEditorTopBar(
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    val cancelLabel = stringResource(R.string.common_cancel)
    val doneLabel = stringResource(R.string.layout_editor_done)
    val cancelInteraction = remember { MutableInteractionSource() }
    val cancelPressed by cancelInteraction.collectIsPressedAsState()
    val doneInteraction = remember { MutableInteractionSource() }
    val donePressed by doneInteraction.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = LayoutEditorTopBarHeight)
            .padding(horizontal = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(72.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(PillShape)
                    .alpha(if (cancelPressed) 0.6f else 1f)
                    .clickable(
                        interactionSource = cancelInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onCancel,
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cancelLabel,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    color = Glass.Ink,
                )
            }
        }

        Text(
            text = stringResource(R.string.layout_editor_title),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 76.dp),
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(72.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(PillShape)
                    .alpha(if (donePressed) 0.6f else 1f)
                    .clickable(
                        interactionSource = doneInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onDone,
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = doneLabel,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.Ink,
                )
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
        color = Glass.InkSoft,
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
            color = Glass.InkSoft,
        )
    }
}

@Composable
private fun LibraryWidgetRow(
    title: String,
    description: String,
    onAdd: () -> Unit,
) {
    val addA11y = stringResource(R.string.layout_editor_add_a11y_format, title)
    GlassLightCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp),
        shape = cardShape(16.dp),
        fill = Glass.LayoutRowFill,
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
                    color = Glass.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = description,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Glass.InkSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RowIconButton(
                icon = GlassIcons.CirclePlus,
                contentDescription = addA11y,
                onClick = onAdd,
            )
        }
    }
}

@Composable
private fun RowIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = Glass.HomeIconTint,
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
    GlassTheme {
        HomeLayoutEditorScreen(
            initialConfig = HomeLayoutConfig.DEFAULT,
            nextAlarmSummary = "明天 07:00",
            onCancel = {},
            onSave = { true },
        )
    }
}
