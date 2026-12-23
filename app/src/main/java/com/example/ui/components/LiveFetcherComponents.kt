package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.portal.FetchMode
import com.example.data.portal.PortalSection
import com.example.i18n.AppStrings
import com.example.ui.theme.DarkSkyPrimary
import com.example.ui.theme.DarkTurquoiseSecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

enum class FetcherHealthTone {
    CONNECTED,
    PENDING,
    ERROR,
    NEUTRAL
}

data class FetcherConnectionSnapshot(
    val tone: FetcherHealthTone,
    val badge: String,
    val headline: String,
    val explanation: String
)

@Composable
private fun toneAccent(tone: FetcherHealthTone): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    return when (tone) {
        FetcherHealthTone.CONNECTED -> if (isDark) StatusSuccess else Color(0xFF157A52)
        FetcherHealthTone.PENDING -> if (isDark) StatusWarning else Color(0xFFB37400)
        FetcherHealthTone.ERROR -> if (isDark) StatusError else MaterialTheme.colorScheme.error
        FetcherHealthTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
private fun toneContainer(tone: FetcherHealthTone): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    return when (tone) {
        FetcherHealthTone.CONNECTED -> if (isDark) StatusSuccessContainer else Color(0xFFE1F6EC)
        FetcherHealthTone.PENDING -> if (isDark) StatusWarningContainer else Color(0xFFFFF4DC)
        FetcherHealthTone.ERROR -> if (isDark) StatusErrorContainer else MaterialTheme.colorScheme.errorContainer
        FetcherHealthTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant
    }
}

@Composable
fun FetcherHeroBanner(
    title: String,
    subtitle: String,
    refreshDesc: String,
    openPortalDesc: String,
    isBusy: Boolean,
    onReload: () -> Unit,
    onOpenPortal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val bannerBrush = if (isDark) {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFF0B3060), Color(0xFF0B467D), Color(0xFF0A6E85))
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFF063C82), Color(0xFF0B5AA8), Color(0xFF0E94A8))
        )
    }
    val accent = if (isDark) DarkTurquoiseSecondary else Color(0xFF4BE8E4)

    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shadowElevation = if (isDark) 4.dp else 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bannerBrush)
        ) {
            // Subtle Haryana-inspired civic map silhouette on trailing edge
            Canvas(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 112.dp, height = 88.dp)
                    .padding(end = 8.dp)
            ) {
                val w = size.width
                val h = size.height
                val outline = Path().apply {
                    moveTo(w * 0.42f, h * 0.08f)
                    lineTo(w * 0.62f, h * 0.14f)
                    lineTo(w * 0.72f, h * 0.30f)
                    lineTo(w * 0.82f, h * 0.46f)
                    lineTo(w * 0.76f, h * 0.68f)
                    lineTo(w * 0.60f, h * 0.88f)
                    lineTo(w * 0.42f, h * 0.80f)
                    lineTo(w * 0.22f, h * 0.66f)
                    lineTo(w * 0.14f, h * 0.44f)
                    lineTo(w * 0.28f, h * 0.26f)
                    close()
                }
                drawPath(path = outline, color = accent.copy(alpha = 0.08f))
                drawPath(
                    path = outline,
                    color = accent.copy(alpha = 0.34f),
                    style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawLine(
                    color = accent.copy(alpha = 0.18f),
                    start = Offset(w * 0.28f, h * 0.38f),
                    end = Offset(w * 0.72f, h * 0.42f),
                    strokeWidth = 1.2f
                )
                drawLine(
                    color = accent.copy(alpha = 0.18f),
                    start = Offset(w * 0.46f, h * 0.18f),
                    end = Offset(w * 0.56f, h * 0.78f),
                    strokeWidth = 1.2f
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.75f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD8EBFA),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onReload,
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .testTag("lookup_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = refreshDesc,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onOpenPortal,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .testTag("lookup_open_webview_icon")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = openPortalDesc,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FetcherModeSegmentedBar(
    selectedMode: FetchMode,
    strings: AppStrings,
    onSelectMode: (FetchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val activeBrush = if (isDark) {
        Brush.horizontalGradient(colors = listOf(Color(0xFF0E6C8C), DarkTurquoiseSecondary))
    } else {
        Brush.horizontalGradient(colors = listOf(Color(0xFF064789), Color(0xFF0E9AB8)))
    }
    val items = listOf(
        Triple(FetchMode.OFFICIAL_PORTAL, strings.lookupModeOfficial, Icons.Filled.Public to "fetch_mode_official"),
        Triple(FetchMode.BROWSER_ASSISTED, strings.lookupModeLocalImport, Icons.Filled.UploadFile to "fetch_mode_assisted"),
        Triple(FetchMode.BACKEND_INTEGRATION, strings.lookupModeBackend, Icons.Filled.Layers to "fetch_mode_backend")
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (mode, label, meta) ->
            val (icon, tag) = meta
            val active = selectedMode == mode
            Surface(
                onClick = { onSelectMode(mode) },
                shape = RoundedCornerShape(16.dp),
                color = if (active) Color.Transparent else MaterialTheme.colorScheme.surface,
                border = if (active) null else BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline
                ),
                shadowElevation = if (active) 3.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (active) Modifier.background(activeBrush) else Modifier)
                    .testTag(tag)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FetcherConnectionCard(
    title: String,
    badgeLabel: String,
    tone: FetcherHealthTone,
    headline: String,
    explanation: String,
    sessionSummary: String,
    latencyLabel: String?,
    countdownLabel: String?,
    priorityBadge: String?,
    cachedBadge: String?,
    isBusy: Boolean,
    strings: AppStrings,
    onResync: () -> Unit,
    onClearCache: () -> Unit,
    onResetSession: () -> Unit,
    modifier: Modifier = Modifier,
    errorActions: (@Composable () -> Unit)? = null
) {
    var detailsExpanded by remember { mutableStateOf(false) }
    val accent = toneAccent(tone)
    val badgeBg = toneContainer(tone)
    val statusIcon = when (tone) {
        FetcherHealthTone.CONNECTED -> Icons.Filled.CheckCircle
        FetcherHealthTone.PENDING -> Icons.Filled.Schedule
        FetcherHealthTone.ERROR -> Icons.Filled.CloudOff
        FetcherHealthTone.NEUTRAL -> Icons.Filled.Info
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("lookup_connection_status_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Status Check/Icon + Title + Truthful Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 2: Verified Shield + Portal Host
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Row 3: Truthful Status Summary + Circular Expand Chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { detailsExpanded = !detailsExpanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(start = 5.dp, end = 5.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.7f))
                    )
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (tone == FetcherHealthTone.ERROR) 3 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (detailsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (detailsExpanded) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            errorActions?.invoke()

            AnimatedVisibility(visible = detailsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${strings.lookupSessionDetailsTitle} · $sessionSummary",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                            val metaParts = buildList {
                                if (!priorityBadge.isNullOrBlank()) add(priorityBadge)
                                if (!countdownLabel.isNullOrBlank()) add(countdownLabel)
                                if (!latencyLabel.isNullOrBlank()) add(latencyLabel)
                                if (!cachedBadge.isNullOrBlank()) add(cachedBadge)
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = onResync,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("lookup_resync_api_button")
                                ) {
                                    Text(
                                        text = strings.resyncApiAction,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(
                                    onClick = onClearCache,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("lookup_clear_cache_button")
                                ) {
                                    Text(
                                        text = strings.lookupClearCacheAction,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(
                                    onClick = onResetSession,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("lookup_reset_token_button")
                                ) {
                                    Text(
                                        text = strings.resetSessionTokenAction,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
        }
    }
}

private fun moduleIcon(section: PortalSection): ImageVector = when (section) {
    PortalSection.NAKAL -> Icons.Filled.Description
    PortalSection.NAKAL_VERIFY -> Icons.Filled.CheckCircle
    PortalSection.GIRDAWARI -> Icons.Filled.Grass
    PortalSection.MUTATION -> Icons.Filled.SwapHoriz
    PortalSection.COURT_CASES -> Icons.Filled.Gavel
    PortalSection.DEED -> Icons.Filled.FolderOpen
    PortalSection.APPOINTMENT_SLOTS -> Icons.Filled.CalendarMonth
    PortalSection.COLLECTOR_RATES -> Icons.Filled.AccountBalance
    else -> Icons.Filled.Description
}

@Composable
fun FetcherModuleTileStrip(
    title: String,
    modules: List<PortalSection>,
    selectedSection: PortalSection,
    labelProvider: (PortalSection) -> String,
    onSelectModule: (PortalSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val activeAccent = if (isDark) DarkTurquoiseSecondary else MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.GridView,
                contentDescription = null,
                tint = activeAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            modules.forEach { mod ->
                val active = mod == selectedSection
                Surface(
                    onClick = { onSelectModule(mod) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) {
                        if (isDark) Color(0xFF14385A) else Color(0xFFEAF3FE)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (active) 1.5.dp else 1.dp,
                        color = if (active) {
                            if (isDark) activeAccent else Color(0xFF1683D8)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    shadowElevation = if (active) 2.dp else 0.dp,
                    modifier = Modifier
                        .width(86.dp)
                        .heightIn(min = 82.dp)
                        .testTag("lookup_chip_${mod.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = moduleIcon(mod),
                            contentDescription = null,
                            tint = if (active) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = labelProvider(mod),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FetcherDropdownField(
    label: String,
    selectedLabel: String,
    enabled: Boolean,
    leadingIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val fieldBg = if (isDark) Color(0xFF0D1F35) else Color(0xFFF3F7FC)
    val iconColor = if (isDark) DarkTurquoiseSecondary else Color(0xFF063B83)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(22.dp)
        )
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            color = fieldBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 54.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) Color(0xFFC5D8EC) else Color(0xFF142B47),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun FetcherCaptchaHeaderAndAction(
    title: String,
    statusLabel: String,
    statusTone: FetcherHealthTone,
    modifier: Modifier = Modifier
) {
    val accent = toneAccent(statusTone)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = if (statusTone == FetcherHealthTone.CONNECTED) accent else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun FetcherPrimaryActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingChevron: Boolean = false
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val gradient = if (enabled) {
        Brush.horizontalGradient(
            colors = if (isDark) listOf(DarkTurquoiseSecondary, DarkSkyPrimary) else listOf(Color(0xFF064789), Color(0xFF0EA3BA))
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
        )
    }

    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(gradient)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingChevron && !loading) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
