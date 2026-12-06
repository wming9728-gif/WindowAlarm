package cn.xmeverylucky.pane.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.FeatureGuide
import com.kyant.shapes.RoundedRectangle

/**
 * 按需功能引导半屏液态玻璃底部卡片（用于首页响铃测试、习惯打卡、首页布局、以及设置页预览）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeatureGuideSheet(
    guide: FeatureGuide?,
    isPreview: Boolean,
    hasWaterReminder: Boolean,
    onDismiss: () -> Unit,
    onPrimaryAction: (FeatureGuide) -> Unit,
) {
    BackHandler(enabled = guide != null) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = guide != null,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(160)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = guide != null,
                enter = slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(160)),
            ) {
                if (guide != null) {
                    val sheetShape = cardShape(28.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .navigationBarsPadding()
                            .clip(sheetShape)
                            .background(Glass.SurfaceBase)
                            .border(0.9.dp, Glass.Rim, sheetShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 顶部拖动条指示
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(PillShape)
                                .background(Glass.Ink.copy(alpha = 0.18f)),
                        )

                        when (guide) {
                            FeatureGuide.LOCK_SCREEN_TEST -> {
                                PowerLockDemoAnimation()
                                Text(
                                    text = stringResource(R.string.feature_guide_lock_test_title),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Glass.Ink,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(R.string.feature_guide_lock_test_desc),
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    color = Glass.InkSoft,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(2.dp))
                                LiquidButton(
                                    onClick = { onPrimaryAction(guide) },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    tint = Glass.Accent,
                                ) {
                                    Text(
                                        text = stringResource(R.string.feature_guide_lock_test_cta),
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                TextButton(onClick = onDismiss) {
                                    Text(
                                        text = stringResource(
                                            if (isPreview) R.string.common_close else R.string.feature_guide_later,
                                        ),
                                        fontSize = 13.5.sp,
                                        color = Glass.InkSoft,
                                    )
                                }
                            }

                            FeatureGuide.HABIT_GENTLE -> {
                                WaterHabitPreviewAnimation()
                                Text(
                                    text = stringResource(R.string.feature_guide_habit_title),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Glass.Ink,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(R.string.feature_guide_habit_desc),
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    color = Glass.InkSoft,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(2.dp))
                                val canQuickCreate = !isPreview && !hasWaterReminder
                                LiquidButton(
                                    onClick = {
                                        if (canQuickCreate) onPrimaryAction(guide) else onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    tint = Glass.WaterBlue,
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (canQuickCreate) R.string.feature_guide_habit_cta_create else R.string.feature_guide_got_it,
                                        ),
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (canQuickCreate) {
                                    TextButton(onClick = onDismiss) {
                                        Text(
                                            text = stringResource(R.string.feature_guide_browse_first),
                                            fontSize = 13.5.sp,
                                            color = Glass.InkSoft,
                                        )
                                    }
                                }
                            }

                            FeatureGuide.HOME_LAYOUT -> {
                                LayoutGuidePreviewCard()
                                Text(
                                    text = stringResource(R.string.feature_guide_layout_title),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Glass.Ink,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(R.string.feature_guide_layout_desc),
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    color = Glass.InkSoft,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(2.dp))
                                LiquidButton(
                                    onClick = {
                                        if (isPreview) onPrimaryAction(guide) else onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    tint = Glass.Accent,
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (isPreview) R.string.feature_guide_layout_cta_open else R.string.feature_guide_layout_cta_start,
                                        ),
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (isPreview) {
                                    TextButton(onClick = onDismiss) {
                                        Text(
                                            text = stringResource(R.string.common_close),
                                            fontSize = 13.5.sp,
                                            color = Glass.InkSoft,
                                        )
                                    }
                                }
                            }

                            FeatureGuide.EDIT_RANDOM_MODE, FeatureGuide.EDIT_GENTLE_STYLE -> {
                                // 设置页「使用引导」中预览闹钟编辑页高级项
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.feature_guide_edit_advanced_title),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Glass.Ink,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    InlineGuideInfoBlock(
                                        title = stringResource(R.string.feature_guide_random_title),
                                        desc = stringResource(R.string.feature_guide_random_desc),
                                    )
                                    InlineGuideInfoBlock(
                                        title = stringResource(R.string.feature_guide_gentle_title),
                                        desc = stringResource(R.string.feature_guide_gentle_desc),
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                LiquidButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    tint = Glass.Accent,
                                ) {
                                    Text(
                                        text = stringResource(R.string.feature_guide_got_it),
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayoutGuidePreviewCard() {
    val chips = listOf(
        stringResource(R.string.feature_guide_layout_chip_next),
        stringResource(R.string.feature_guide_layout_chip_nap),
        stringResource(R.string.feature_guide_layout_chip_sleep),
        stringResource(R.string.feature_guide_layout_chip_holiday),
    )
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = Glass.FillSubtle,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                GlassIcons.LayoutGrid,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Glass.Accent,
            )
            Text(
                text = stringResource(R.string.feature_guide_layout_preview_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Glass.Ink,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chips.forEach { label ->
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = Glass.Ink,
                    modifier = Modifier
                        .clip(PillShape)
                        .background(Glass.Chip)
                        .border(0.6.dp, Glass.Rim, PillShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun InlineGuideInfoBlock(
    title: String,
    desc: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedRectangle(16.dp))
            .background(Glass.FillSubtle)
            .border(0.6.dp, Glass.Rim, RoundedRectangle(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.Ink,
        )
        Text(
            text = desc,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = Glass.InkSoft,
        )
    }
}

/**
 * 闹钟编辑页高级项内联轻量提示卡（不阻断当前编辑，点击关闭后不再自动弹出）。
 */
@Composable
fun InlineFeatureGuideCard(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedRectangle(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Glass.Accent.copy(alpha = 0.10f))
            .border(0.75.dp, Glass.Accent.copy(alpha = 0.28f), shape)
            .padding(start = 12.dp, top = 10.dp, end = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = GlassIcons.Info,
            contentDescription = null,
            modifier = Modifier.padding(top = 2.dp).size(16.dp),
            tint = Glass.Accent,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Glass.Ink,
            )
            Text(
                text = description,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = Glass.InkSoft,
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.common_close),
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = GlassIcons.Close,
                contentDescription = stringResource(R.string.common_close),
                modifier = Modifier.size(14.dp),
                tint = Glass.InkSoft,
            )
        }
    }
}
