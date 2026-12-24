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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.Error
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
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.unit.sp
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

/**
 * Soft pale-blue background with sweeping sky/cyan wave curves along the bottom,
 * matching the approved Jamabandi Smart Fetch visual design.
 */
@Composable
fun SmartFetchWaveBackground(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val bgTop = if (isDark) Color(0xFF06162C) else Color(0xFFEDF7FE)
    val bgMid = if (isDark) Color(0xFF071C36) else Color(0xFFF3FAFF)
    val bgBottom = if (isDark) Color(0xFF082242) else Color(0xFFE4F4FE)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgMid, bgBottom)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft pale inner wave rising gently toward top-right of lower region
            val upperWave = Path().apply {
                moveTo(0f, h * 0.86f)
                cubicTo(w * 0.25f, h * 0.83f, w * 0.56f, h * 0.72f, w, h * 0.65f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = upperWave,
                brush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF0E4A7A).copy(alpha = 0.26f), Color(0xFF0B2F56).copy(alpha = 0.14f))
                    } else {
                        listOf(Color(0xFF9EE0FF).copy(alpha = 0.36f), Color(0xFFD6F1FF).copy(alpha = 0.18f))
                    },
                    startY = h * 0.65f,
                    endY = h
                )
            )

            // Main bright sky-blue wave sweeping across lower right
            val midWave = Path().apply {
                moveTo(-w * 0.05f, h * 0.94f)
                cubicTo(w * 0.28f, h * 0.86f, w * 0.58f, h * 0.76f, w * 1.05f, h * 0.72f)
                lineTo(w * 1.05f, h)
                lineTo(-w * 0.05f, h)
                close()
            }
            drawPath(
                path = midWave,
                brush = Brush.horizontalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF0E538C).copy(alpha = 0.38f), Color(0xFF0E79A8).copy(alpha = 0.42f))
                    } else {
                        listOf(Color(0xFF69CEFF).copy(alpha = 0.52f), Color(0xFF39BCFF).copy(alpha = 0.58f))
                    }
                )
            )

            // Crisp soft white ribbon highlight gliding through the wave
            val ribbon = Path().apply {
                moveTo(-w * 0.05f, h * 0.96f)
                cubicTo(w * 0.30f, h * 0.88f, w * 0.66f, h * 0.81f, w * 1.05f, h * 0.80f)
            }
            drawPath(
                path = ribbon,
                color = if (isDark) Color(0xFF55BEFF).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.55f),
                style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            )

            // Bottom-left deep cyan swoosh anchoring the floating bottom navigation
            val lowerWave = Path().apply {
                moveTo(-w * 0.05f, h * 0.92f)
                cubicTo(w * 0.26f, h * 0.88f, w * 0.68f, h * 0.90f, w * 1.05f, h * 0.85f)
                lineTo(w * 1.05f, h)
                lineTo(-w * 0.05f, h)
                close()
            }
            drawPath(
                path = lowerWave,
                brush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF0A3966).copy(alpha = 0.48f), Color(0xFF071E3B).copy(alpha = 0.68f))
                    } else {
                        listOf(Color(0xFF83D9FF).copy(alpha = 0.50f), Color(0xFFC2EBFF).copy(alpha = 0.72f))
                    },
                    startY = h * 0.85f,
                    endY = h
                )
            )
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val isConnected = tone == FetcherHealthTone.CONNECTED
    val navyInk = if (isDark) Color(0xFFEAF3FF) else Color(0xFF032D68)
    val iconBlue = if (isDark) DarkTurquoiseSecondary else Color(0xFF003B8E)
    val bodyInk = if (isDark) Color(0xFFCEE0F5) else Color(0xFF102A49)
    val subtleInk = if (isDark) Color(0xFF9AB7D4) else Color(0xFF284766)

    val badgeAccent = when (tone) {
        FetcherHealthTone.CONNECTED -> if (isDark) StatusSuccess else Color(0xFF0D7C3E)
        FetcherHealthTone.PENDING -> if (isDark) StatusWarning else Color(0xFF9B6400)
        FetcherHealthTone.ERROR -> if (isDark) StatusError else Color(0xFFB3261E)
        FetcherHealthTone.NEUTRAL -> if (isDark) Color(0xFFA9C6E4) else Color(0xFF3E6080)
    }
    val badgeBg = when (tone) {
        FetcherHealthTone.CONNECTED -> if (isDark) Color(0xFF0F3E2A) else Color(0xFFD9F7E4)
        FetcherHealthTone.PENDING -> if (isDark) StatusWarningContainer else Color(0xFFFFF4DC)
        FetcherHealthTone.ERROR -> if (isDark) StatusErrorContainer else Color(0xFFFDECEC)
        FetcherHealthTone.NEUTRAL -> if (isDark) Color(0xFF152C4A) else Color(0xFFEBF4FC)
    }
    val badgeBorder = when (tone) {
        FetcherHealthTone.CONNECTED -> if (isDark) StatusSuccess.copy(alpha = 0.55f) else Color(0xFF56CF8B)
        FetcherHealthTone.PENDING -> badgeAccent.copy(alpha = 0.45f)
        FetcherHealthTone.ERROR -> badgeAccent.copy(alpha = 0.45f)
        FetcherHealthTone.NEUTRAL -> if (isDark) Color(0xFF2D5075) else Color(0xFFC0D8EE)
    }

    val headerIcon = when (tone) {
        FetcherHealthTone.CONNECTED -> Icons.Filled.Info
        FetcherHealthTone.PENDING -> Icons.Filled.Schedule
        FetcherHealthTone.ERROR -> Icons.Filled.CloudOff
        FetcherHealthTone.NEUTRAL -> Icons.Filled.Info
    }
    val headerIconTint = when (tone) {
        FetcherHealthTone.CONNECTED -> iconBlue
        FetcherHealthTone.PENDING -> badgeAccent
        FetcherHealthTone.ERROR -> badgeAccent
        FetcherHealthTone.NEUTRAL -> iconBlue
    }
    val cardBorderColor = when (tone) {
        FetcherHealthTone.CONNECTED -> if (isDark) Color(0xFF256B63) else Color(0xFFBBEAD9)
        FetcherHealthTone.PENDING -> if (isDark) Color(0xFF5B4920) else Color(0xFFF0D59E)
        FetcherHealthTone.ERROR -> if (isDark) Color(0xFF6B2A30) else Color(0xFFF0C2C5)
        FetcherHealthTone.NEUTRAL -> if (isDark) Color(0xFF1F3D66) else Color(0xFFD0E4F4)
    }
    val cardBrush = when (tone) {
        FetcherHealthTone.CONNECTED -> if (isDark) {
            Brush.linearGradient(colors = listOf(Color(0xFF0D2842), Color(0xFF0E3839)))
        } else {
            Brush.linearGradient(colors = listOf(Color(0xFFEBF8FF), Color(0xFFD8F7EB)))
        }
        FetcherHealthTone.PENDING -> if (isDark) {
            Brush.linearGradient(colors = listOf(Color(0xFF172742), Color(0xFF2B2820)))
        } else {
            Brush.linearGradient(colors = listOf(Color(0xFFFFFFFF), Color(0xFFFFF8E8)))
        }
        FetcherHealthTone.ERROR -> if (isDark) {
            Brush.linearGradient(colors = listOf(Color(0xFF18243E), Color(0xFF331B22)))
        } else {
            Brush.linearGradient(colors = listOf(Color(0xFFFFFFFF), Color(0xFFFFF2F2)))
        }
        FetcherHealthTone.NEUTRAL -> if (isDark) {
            Brush.linearGradient(colors = listOf(Color(0xFF0E223F), Color(0xFF102A4B)))
        } else {
            Brush.linearGradient(colors = listOf(Color(0xFFFFFFFF), Color(0xFFF0F8FF)))
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, cardBorderColor),
        shadowElevation = if (isDark) 3.dp else 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("lookup_connection_status_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
        ) {
            // Decorative translucent Wi-Fi signal watermark shown ONLY when genuinely connected
            if (isConnected) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(width = 104.dp, height = 84.dp)
                        .padding(end = 8.dp, bottom = 2.dp)
                ) {
                    val cx = size.width * 0.56f
                    val cy = size.height * 0.88f
                    val arcColor = if (isDark) Color(0xFF4BE3C2).copy(alpha = 0.22f) else Color(0xFF53D7B8).copy(alpha = 0.42f)
                    listOf(22.dp, 38.dp, 54.dp).forEachIndexed { idx, radiusDp ->
                        val r = radiusDp.toPx()
                        drawArc(
                            color = arcColor.copy(alpha = arcColor.alpha * (1f - idx * 0.14f)),
                            startAngle = -140f,
                            sweepAngle = 100f,
                            useCenter = false,
                            topLeft = Offset(cx - r, cy - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    drawCircle(
                        color = arcColor,
                        radius = 5.5.dp.toPx(),
                        center = Offset(cx, cy - 6.dp.toPx())
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Row 1: Blue Info Icon + "Portal connection" + Honest Live Status Pill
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
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = headerIconTint,
                            modifier = Modifier.size(23.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            fontWeight = FontWeight.Bold,
                            color = navyInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeBg,
                        border = BorderStroke(1.dp, badgeBorder),
                        modifier = Modifier.testTag("lookup_connection_status_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(badgeAccent)
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeAccent,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Row 2: Solid Blue Shield + Portal Identity
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = iconBlue,
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = bodyInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Row 3: Honest Session Status Line (tappable to expand/collapse details)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) { detailsExpanded = !detailsExpanded }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tone) {
                        FetcherHealthTone.CONNECTED -> {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (isDark) StatusSuccess else Color(0xFF0E8834),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        FetcherHealthTone.PENDING -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = badgeAccent
                            )
                        }
                        FetcherHealthTone.ERROR -> {
                            Icon(
                                imageVector = Icons.Filled.Error,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        FetcherHealthTone.NEUTRAL -> {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = subtleInk,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                        fontWeight = FontWeight.Medium,
                        color = if (tone == FetcherHealthTone.ERROR) badgeAccent else subtleInk,
                        maxLines = if (tone == FetcherHealthTone.ERROR) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                errorActions?.invoke()

                AnimatedVisibility(visible = detailsExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HorizontalDivider(color = cardBorderColor.copy(alpha = 0.7f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = subtleInk,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${strings.lookupSessionDetailsTitle} · $sessionSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = subtleInk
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
                                color = subtleInk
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
    val activeAccent = if (isDark) DarkTurquoiseSecondary else Color(0xFF004BB5)
    val selectedBorder = if (isDark) DarkTurquoiseSecondary else Color(0xFF1477F2)
    val cardBorder = if (isDark) Color(0xFF1F3D66) else Color(0xFFD5E7F5)
    val cardBg = if (isDark) Color(0xFF0D2140) else Color(0xFFFFFFFF)
    val headingInk = if (isDark) Color(0xFFEAF3FF) else Color(0xFF032D68)
    val scrollState = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDark) 3.dp else 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.GridView,
                    contentDescription = null,
                    tint = activeAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val tileSpacing = 8.dp
                // Size tiles so all 4 primary modules sit evenly side by side when space allows,
                // and scroll cleanly on narrow devices or when more modules are present.
                val visibleFourWidth = ((maxWidth - (tileSpacing * 3)) / 4f).coerceIn(72.dp, 98.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(tileSpacing)
                ) {
                    modules.forEach { mod ->
                        val active = mod == selectedSection
                        Surface(
                            onClick = { onSelectModule(mod) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) {
                                if (isDark) Color(0xFF143B64) else Color(0xFFF3F9FF)
                            } else {
                                if (isDark) Color(0xFF102849) else Color(0xFFFFFFFF)
                            },
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) {
                                    selectedBorder
                                } else {
                                    if (isDark) Color(0xFF23436E) else Color(0xFFDFECF7)
                                }
                            ),
                            shadowElevation = if (active) 2.dp else 1.dp,
                            modifier = Modifier
                                .width(visibleFourWidth)
                                .heightIn(min = 86.dp)
                                .testTag("lookup_chip_${mod.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 5.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = moduleIcon(mod),
                                    contentDescription = null,
                                    tint = if (active) {
                                        if (isDark) DarkTurquoiseSecondary else Color(0xFF0055C4)
                                    } else {
                                        if (isDark) Color(0xFFBBD2EA) else Color(0xFF0D2E57)
                                    },
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = labelProvider(mod),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp
                                    ),
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) {
                                        if (isDark) Color(0xFFFFFFFF) else Color(0xFF042D66)
                                    } else {
                                        if (isDark) Color(0xFFB8CFE8) else Color(0xFF143154)
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Dynamic thin blue horizontal scroll/progress indicator below the module row
            if (modules.size > 1) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 0.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackWidth = (maxWidth * 0.56f).coerceIn(110.dp, 220.dp)
                    val thumbFraction = (4f / modules.size.toFloat()).coerceIn(0.32f, 0.72f)
                    val thumbWidth = trackWidth * thumbFraction
                    val maxTravel = (trackWidth - thumbWidth).coerceAtLeast(0.dp)
                    val scrollFraction = if (scrollState.maxValue > 0) {
                        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val thumbOffset = maxTravel * scrollFraction

                    Box(
                        modifier = Modifier
                            .width(trackWidth)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isDark) Color(0xFF1C3A60) else Color(0xFFD8E8F8))
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(x = thumbOffset)
                                .width(thumbWidth)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = if (isDark) {
                                            listOf(DarkTurquoiseSecondary, DarkSkyPrimary)
                                        } else {
                                            listOf(Color(0xFF005BD1), Color(0xFF1E8BFF))
                                        }
                                    )
                                )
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
    val fieldBg = if (isDark) Color(0xFF0D1F35) else Color(0xFFEFF6FD)
    val fieldBorder = if (isDark) Color(0xFF23436E) else Color(0xFFD5E6F6)
    val iconColor = if (isDark) DarkTurquoiseSecondary else Color(0xFF004BB5)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(24.dp)
        )
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            color = fieldBg,
            border = BorderStroke(1.dp, fieldBorder),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 58.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) Color(0xFFDCEBFF) else Color(0xFF0C2E59),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = if (enabled) {
                            if (isDark) Color(0xFFA7C4E0) else Color(0xFF24456B)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFFA7C4E0) else Color(0xFF143661),
                    modifier = Modifier.size(24.dp)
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
            colors = if (isDark) {
                listOf(Color(0xFF0B5DC2), DarkSkyPrimary)
            } else {
                listOf(Color(0xFF0051CC), Color(0xFF0583EA), Color(0xFF0078E6))
            }
        )
    } else {
        Brush.horizontalGradient(
            colors = if (isDark) {
                listOf(Color(0xFF1C304A), Color(0xFF1C304A))
            } else {
                listOf(Color(0xFFC9DDEE), Color(0xFFC9DDEE))
            }
        )
    }
    val contentTint = if (enabled) Color.White else if (isDark) Color(0xFF8AA5C2) else Color(0xFF47698A)

    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        shadowElevation = if (enabled) 4.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(50))
            .background(gradient)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                shape = RoundedCornerShape(50)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.2.dp,
                        color = contentTint
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    fontWeight = FontWeight.Bold,
                    color = contentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingChevron && !loading) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = contentTint,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(24.dp)
                )
            }
        }
    }
}
