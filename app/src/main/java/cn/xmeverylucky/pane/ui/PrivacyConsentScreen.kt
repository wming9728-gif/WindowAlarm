package cn.xmeverylucky.pane.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LiquidButton
import cn.xmeverylucky.pane.core.designsystem.component.LocalPaneSnackbarHost
import cn.xmeverylucky.pane.core.designsystem.component.PaneCard
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.component.showPaneSnackbar
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline

enum class LegalDoc {
    PRIVACY_POLICY,
    USER_AGREEMENT,
    PERMISSIONS,
    LICENSES,
}

@Composable
internal fun parseBoldAnnotatedString(
    text: String,
    boldColor: Color = MaterialTheme.colorScheme.onSurface,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    while (cursor < text.length) {
        val start = text.indexOf("**", cursor)
        if (start < 0) {
            append(text.substring(cursor))
            break
        }
        val end = text.indexOf("**", start + 2)
        if (end < 0) {
            append(text.substring(cursor))
            break
        }
        if (start > cursor) {
            append(text.substring(cursor, start))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
            append(text.substring(start + 2, end))
        }
        cursor = end + 2
    }
}

@Composable
fun PrivacyConsentScreen(
    onAgree: () -> Unit,
    onDisagree: () -> Unit,
    showRevokedAlarmsNotice: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    var activeDoc by remember { mutableStateOf<LegalDoc?>(null) }

    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                            .border(0.7.dp, scheme.paneOutlineHairline, PillShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(painterResource(PaneIcons.Shield), contentDescription = null, modifier = Modifier.size(15.dp), tint = scheme.onSurface)
                        Text(
                            stringResource(R.string.privacy_consent_badge),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.privacy_consent_title),
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Text(
                            stringResource(R.string.privacy_consent_subtitle),
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            color = scheme.onSurfaceVariant,
                        )
                    }

                    if (showRevokedAlarmsNotice) {
                        PaneCard(
                            Modifier.fillMaxWidth(),
                            shape = cardShape(22.dp),
                            fill = scheme.error.copy(alpha = 0.09f),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    painterResource(PaneIcons.Info),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = scheme.error,
                                )
                                Text(
                                    stringResource(R.string.privacy_revoked_banner_title),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.error,
                                )
                            }
                            Text(
                                parseBoldAnnotatedString(stringResource(R.string.privacy_revoked_banner_desc)),
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = scheme.onSurface,
                            )
                        }
                    }

                    PaneCard(
                        Modifier.fillMaxWidth(),
                        shape = cardShape(26.dp),
                        fill = scheme.surfaceContainer,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            stringResource(R.string.privacy_summary_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        PaneDivider()
                        PrivacyBullet("1", stringResource(R.string.privacy_summary_point_1))
                        PrivacyBullet("2", stringResource(R.string.privacy_summary_point_2))
                        PrivacyBullet("3", stringResource(R.string.privacy_summary_point_3))
                        PrivacyBullet("4", stringResource(R.string.privacy_summary_point_4))
                    }

                    PaneCard(
                        Modifier.fillMaxWidth(),
                        shape = cardShape(22.dp),
                        fill = scheme.surfaceContainer,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.privacy_read_prefix),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = scheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.privacy_policy_label),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.primary,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .clickable { activeDoc = LegalDoc.PRIVACY_POLICY }
                                    .padding(vertical = 4.dp),
                            )
                            Text(
                                stringResource(R.string.user_agreement_label),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.primary,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .clickable { activeDoc = LegalDoc.USER_AGREEMENT }
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LiquidButton(
                        onClick = onAgree,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        tint = scheme.primary,
                    ) {
                        Text(
                            stringResource(R.string.privacy_agree_button),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    TextButton(
                        onClick = onDisagree,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text(
                            stringResource(R.string.privacy_disagree_button),
                            fontSize = 14.sp,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
    }

    activeDoc?.let { doc ->
        LegalDocumentDialog(doc = doc, onDismiss = { activeDoc = null })
    }
}

@Composable
private fun PrivacyBullet(index: String, text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(PillShape)
                .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                .border(0.6.dp, scheme.paneOutlineHairline, PillShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(index, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
        }
        Text(
            parseBoldAnnotatedString(text),
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = scheme.onSurface,
        )
    }
}

@Composable
fun LegalDocumentDialog(
    doc: LegalDoc,
    onDismiss: () -> Unit,
    onOpenSystemSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val snackbarHost = LocalPaneSnackbarHost.current
    val scope = rememberCoroutineScope()
    val title = when (doc) {
        LegalDoc.PRIVACY_POLICY -> stringResource(R.string.about_item_privacy)
        LegalDoc.USER_AGREEMENT -> stringResource(R.string.about_item_agreement)
        LegalDoc.PERMISSIONS -> stringResource(R.string.about_item_permissions)
        LegalDoc.LICENSES -> stringResource(R.string.about_item_licenses)
    }
    val body = when (doc) {
        LegalDoc.PRIVACY_POLICY -> stringResource(R.string.privacy_policy_content)
        LegalDoc.USER_AGREEMENT -> stringResource(R.string.user_agreement_content)
        LegalDoc.PERMISSIONS -> stringResource(R.string.permissions_detail_content)
        LegalDoc.LICENSES -> stringResource(R.string.licenses_content)
    }
    val webUrl = when (doc) {
        LegalDoc.PRIVACY_POLICY -> stringResource(R.string.privacy_policy_url)
        LegalDoc.USER_AGREEMENT -> stringResource(R.string.user_agreement_url)
        else -> ""
    }.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val scheme = MaterialTheme.colorScheme
                Text(
                    parseBoldAnnotatedString(body),
                    fontSize = 13.sp,
                    lineHeight = 21.sp,
                    color = scheme.onSurface,
                )
                if (doc == LegalDoc.LICENSES) {
                    PaneDivider()
                    ExpandableLicenseSection(
                        title = stringResource(R.string.license_fulltext_ofl_title),
                        assetPath = "licenses/OFL-1.1.txt",
                    )
                    ExpandableLicenseSection(
                        title = stringResource(R.string.license_fulltext_mit_tabler_title),
                        assetPath = "licenses/MIT-tabler-icons.txt",
                    )
                    ExpandableLicenseSection(
                        title = stringResource(R.string.license_fulltext_apache_title),
                        assetPath = "licenses/APACHE-2.0.txt",
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.about_dialog_close))
            }
        },
        dismissButton = when {
            webUrl.isNotEmpty() -> {
                {
                    TextButton(onClick = {
                        openUrlSafely(context, webUrl) { msg ->
                            showPaneSnackbar(snackbarHost, scope, msg)
                        }
                    }) {
                        Text(stringResource(R.string.about_open_in_browser))
                    }
                }
            }
            doc == LegalDoc.PERMISSIONS && onOpenSystemSettings != null -> {
                {
                    TextButton(onClick = {
                        onDismiss()
                        onOpenSystemSettings()
                    }) {
                        Text(stringResource(R.string.about_open_settings))
                    }
                }
            }
            else -> null
        },
    )
}

@Composable
private fun ExpandableLicenseSection(
    title: String,
    assetPath: String,
) {
    val context = LocalContext.current
    var expanded by remember(assetPath) { mutableStateOf(false) }
    val fullText = remember(expanded, assetPath) {
        if (!expanded) {
            ""
        } else {
            runCatching {
                context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrDefault(context.getString(R.string.license_load_failed_format, assetPath))
        }
    }

    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(cardShape(14.dp))
            .background(scheme.surfaceContainerHigh)
            .border(0.7.dp, scheme.paneOutlineHairline, cardShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            Text(
                stringResource(if (expanded) R.string.license_collapse else R.string.license_expand),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.primary,
            )
        }
        if (expanded) {
            PaneDivider()
            Text(
                fullText,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontFamily = FontFamily.Monospace,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

internal fun openUrlSafely(
    context: Context,
    url: String,
    onError: (String) -> Unit = {},
) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        onError(context.getString(R.string.common_no_browser))
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun PrivacyConsentScreenPreview() {
    PaneTheme {
        PrivacyConsentScreen(onAgree = {}, onDisagree = {}, showRevokedAlarmsNotice = true)
    }
}
