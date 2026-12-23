package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.i18n.AppStrings
import kotlinx.coroutines.delay

private val HeaderStartNavy = Color(0xFF06152B)
private val HeaderMidNavy = Color(0xFF082041)
private val HeaderEndRoyal = Color(0xFF0A2A52)
private val TurquoiseAccent = Color(0xFF52EEFF)
private val BottomInactiveIce = Color(0xFF9FBBD8)
private val BadgeRed = Color(0xFFE53935)

data class AppBottomDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

data class AppNotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val timeLabel: String,
    val isRead: Boolean = false
)

fun formatUnreadBadgeCount(unreadCount: Int): String? = when {
    unreadCount <= 0 -> null
    unreadCount > 99 -> "99+"
    else -> unreadCount.toString()
}

@Composable
fun JamabandiAppHeader(
    title: String,
    subtitle: String,
    canNavigateBack: Boolean,
    backContentDescription: String,
    homeContentDescription: String,
    menuContentDescription: String,
    onBackClick: () -> Unit,
    onHomeClick: () -> Unit,
    onMenuClick: () -> Unit,
    notificationsContentDescription: String = "Notifications",
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: (() -> Unit)? = null,
    onShowEasterMessage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val badgeText = remember(unreadNotificationsCount) {
        formatUnreadBadgeCount(unreadNotificationsCount)
    }

    // Emblem 5-tap Easter egg state
    var emblemTapCount by remember { mutableIntStateOf(0) }
    var lastEmblemTapAt by remember { mutableLongStateOf(0L) }
    var emblemCelebrate by remember { mutableStateOf(false) }

    LaunchedEffect(emblemCelebrate) {
        if (emblemCelebrate) {
            delay(950)
            emblemCelebrate = false
        }
    }

    // Ultra-gentle sunlight shimmer sweep across right farmland image
    val shimmerTransition = rememberInfiniteTransition(label = "header_sunlight")
    val shimmerX by shimmerTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "header_sunlight_x"
    )

    val titleColor = if (isDark) Color.White else SoftBlueTokens.Navy
    val subtitleColor = if (isDark) Color(0xFFBBD7F2) else SoftBlueTokens.BodyInk
    val iconTint = if (isDark) Color.White else SoftBlueTokens.Navy
    val dividerColor = if (isDark) TurquoiseAccent.copy(alpha = 0.55f) else SoftBlueTokens.Accent.copy(alpha = 0.55f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = if (isDark) {
                        listOf(HeaderStartNavy, HeaderMidNavy, HeaderEndRoyal)
                    } else {
                        listOf(
                            SoftBlueTokens.HeaderTop,
                            SoftBlueTokens.HeaderMid,
                            SoftBlueTokens.HeaderBottom
                        )
                    },
                    start = Offset(0f, 0f),
                    end = Offset(900f, 220f)
                )
            )
            .windowInsetsPadding(
                WindowInsets.statusBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        // Seamlessly faded right-side farmland backdrop image (zero vertical seam)
        Image(
            painter = painterResource(id = R.drawable.img_hero_land_records_1797514267101),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = if (isDark) 0.24f else 0.80f
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.44f to Color.Transparent,
                                0.72f to Color.Black.copy(alpha = 0.65f),
                                1.0f to Color.Black
                            )
                        ),
                        blendMode = BlendMode.DstIn
                    )
                    // Subtle warm-cyan sunlight sweep on the right side
                    val bandCenter = size.width * shimmerX
                    val bandWidth = size.width * 0.26f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (isDark) 0.05f else 0.16f),
                                Color.Transparent
                            ),
                            start = Offset(bandCenter - bandWidth / 2f, 0f),
                            end = Offset(bandCenter + bandWidth / 2f, size.height)
                        )
                    )
                }
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 1. Hamburger menu icon (opens existing left drawer without reloading WebView)
                val menuInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .pressScale(menuInteraction, 0.9f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = menuInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = menuContentDescription,
                            onClick = onMenuClick
                        )
                        .semantics {
                            this.contentDescription = menuContentDescription
                        }
                        .testTag("header_menu_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // 2. Crisp royal-blue emblem (5-tap Easter egg) + vertical divider + two-line title
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    HaryanaBlueEmblem(
                        celebrate = emblemCelebrate,
                        tint = if (isDark) Color(0xFF75CBFF) else SoftBlueTokens.EmblemBlue,
                        innerFill = if (isDark) Color(0xFF0E2C4F) else Color(0xFFE8F6FE),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val now = System.currentTimeMillis()
                                emblemTapCount = if (now - lastEmblemTapAt > 1600L) 1 else emblemTapCount + 1
                                lastEmblemTapAt = now
                                if (emblemTapCount >= 5) {
                                    emblemTapCount = 0
                                    emblemCelebrate = true
                                    onShowEasterMessage?.invoke(
                                        "Jamabandi v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                                    )
                                }
                            }
                            .testTag("header_emblem_button")
                    )

                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(dividerColor)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 17.5.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = subtitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 3. Circular white Home icon button
                HeaderCircleIconButton(
                    icon = Icons.Filled.Home,
                    contentDescription = homeContentDescription,
                    badgeText = null,
                    isDark = isDark,
                    testTag = "header_home_button",
                    onClick = onHomeClick
                )

                // 4. Circular white Notification Bell icon button (real unread count only; hidden at 0)
                if (onNotificationsClick != null) {
                    HeaderCircleIconButton(
                        icon = Icons.Filled.Notifications,
                        contentDescription = if (badgeText != null) {
                            "$notificationsContentDescription ($badgeText)"
                        } else {
                            notificationsContentDescription
                        },
                        badgeText = badgeText,
                        isDark = isDark,
                        testTag = "header_notifications_button",
                        onClick = onNotificationsClick
                    )
                } else if (canNavigateBack) {
                    HeaderCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = backContentDescription,
                        badgeText = null,
                        isDark = isDark,
                        testTag = "header_back_button",
                        onClick = onBackClick
                    )
                }
            }

            // Hairline ice-blue bottom seam
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        if (isDark) Color(0xFF1F3C66) else Color(0xFFBCE3F7)
                    )
            )
        }
    }
}

@Composable
private fun HeaderCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    badgeText: String?,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.89f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "header_circle_scale"
    )

    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .semantics {
                this.contentDescription = contentDescription
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(42.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = if (isDark) 0.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = SoftBlueTokens.Navy.copy(alpha = 0.14f),
                        spotColor = SoftBlueTokens.Navy.copy(alpha = 0.14f)
                    )
                    .clip(CircleShape)
                    .background(
                        if (isDark) Color(0xFF102A4D) else Color.White.copy(alpha = 0.96f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isDark) Color(0xFF285385) else Color(0xFFC2E4F7),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFF66C4FF) else SoftBlueTokens.Accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 1.dp, y = (-1).dp)
                        .heightIn(min = 18.dp)
                        .clip(CircleShape)
                        .background(BadgeRed)
                        .border(1.dp, Color.White, CircleShape)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                        .testTag("header_notifications_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun JamabandiBottomNav(
    destinations: List<AppBottomDestination>,
    currentRoute: String,
    onSelectDestination: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val pillBg = if (isDark) Color(0xF50B1D38) else Color(0xF8FFFFFF)
    val pillBorder = if (isDark) Color(0xFF1F3C66) else Color(0xFFC9E5F5)
    val dividerColor = if (isDark) Color(0xFF1F3C66) else Color(0xFFD6EAF7)
    val outerBg = if (isDark) SoftBlueTokens.DarkSkyBottom else SoftBlueTokens.SkyBottom

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(outerBg)
            .windowInsetsPadding(
                WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder),
            shadowElevation = if (isDark) 2.dp else 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { index, dest ->
                    val isSelected = currentRoute == dest.route
                    val interactionSource = remember { MutableInteractionSource() }
                    val iconTint = if (isSelected) {
                        if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent
                    } else {
                        if (isDark) BottomInactiveIce else SoftBlueTokens.Navy.copy(alpha = 0.72f)
                    }
                    val indicatorScale by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nav_indicator_scale"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .pressScale(interactionSource, 0.94f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectDestination(dest.route) }
                            )
                            .semantics {
                                this.role = Role.Tab
                                this.selected = isSelected
                                this.contentDescription = dest.label
                            }
                            .padding(horizontal = 2.dp, vertical = 5.dp)
                            .testTag(dest.tag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = iconTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(3.dp)
                                .graphicsLayer {
                                    scaleX = indicatorScale
                                    alpha = indicatorScale
                                }
                                .clip(CircleShape)
                                .background(
                                    if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent
                                )
                        )
                    }

                    if (index < destinations.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(dividerColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun JamabandiNavRail(
    destinations: List<AppBottomDestination>,
    currentRoute: String,
    onSelectDestination: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = if (isDark) HeaderStartNavy else Color(0xFFF3FAFF)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        destinations.forEach { dest ->
            val isSelected = currentRoute == dest.route
            NavigationRailItem(
                selected = isSelected,
                onClick = { onSelectDestination(dest.route) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                    )
                },
                label = {
                    Text(
                        text = dest.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Color.White,
                    selectedTextColor = if (isDark) TurquoiseAccent else SoftBlueTokens.Accent,
                    indicatorColor = if (isDark) Color(0xFF0E68BF) else SoftBlueTokens.Accent,
                    unselectedIconColor = if (isDark) BottomInactiveIce else SoftBlueTokens.Navy.copy(alpha = 0.72f),
                    unselectedTextColor = if (isDark) BottomInactiveIce else SoftBlueTokens.Navy.copy(alpha = 0.72f)
                ),
                modifier = Modifier.testTag(dest.tag)
            )
        }
    }
}

@Composable
fun AboutAppDialog(
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.aboutDialogTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${strings.aboutVersionPrefix}: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.aboutDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(strings.aboutCloseButton)
            }
        }
    )
}

@Composable
fun RateAppUnavailableDialog(
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.rateUnavailableTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Text(
                text = strings.rateUnavailableBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.rateUnavailableClose)
            }
        }
    )
}

@Composable
fun PrivacyPolicyDialog(
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.privacyPolicyTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Text(
                text = strings.privacyPolicyBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(strings.privacyPolicyClose)
            }
        }
    )
}

@Composable
fun NotificationsDialog(
    strings: AppStrings,
    notifications: List<AppNotificationItem>,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.notificationsTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .testTag("notifications_empty_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = strings.notificationsEmptyTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.notificationsEmptyBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    notifications.forEachIndexed { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = item.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < notifications.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(strings.notificationsClose)
            }
        },
        dismissButton = {
            if (notifications.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text(strings.notificationsClearAll)
                }
            }
        }
    )
}
