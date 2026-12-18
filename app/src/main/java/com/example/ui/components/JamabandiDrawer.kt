package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.portal.PortalSection
import com.example.i18n.AppStrings
import com.example.ui.ROUTE_GUIDE
import com.example.ui.ROUTE_PORTAL
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class DrawerAction(
    val id: String,
    val isPrimaryPortalSection: Boolean
) {
    PORTAL_HOME("portal-home", true),
    NAKAL("nakal", true),
    INTKAL("intkal", true),
    NAKSHA("naksha", true),
    REFRESH_SESSION("refresh-session", true),
    DESKTOP_FIT("desktop-fit", true),
    PRINT("print", true),
    PDF("pdf", true),
    ABOUT("about", false),
    RATE("rate", false),
    SHARE("share", false),
    PRIVACY("privacy", false),
    SETTINGS("settings", false)
}

fun drawerOrderedPrimaryActions(): List<DrawerAction> =
    DrawerAction.entries.filter { it.isPrimaryPortalSection }

fun drawerOrderedSecondaryActions(): List<DrawerAction> =
    DrawerAction.entries.filter { !it.isPrimaryPortalSection }

fun drawerActionToPortalSection(action: DrawerAction): PortalSection? = when (action) {
    DrawerAction.PORTAL_HOME -> PortalSection.HOME
    DrawerAction.NAKAL -> PortalSection.NAKAL
    DrawerAction.INTKAL -> PortalSection.MUTATION
    DrawerAction.NAKSHA -> PortalSection.MAP
    else -> null
}

fun isDrawerActionSelected(
    action: DrawerAction,
    currentRoute: String,
    currentSection: PortalSection,
    desktopViewport: Boolean
): Boolean = when (action) {
    DrawerAction.PORTAL_HOME -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.HOME
    DrawerAction.NAKAL -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.NAKAL
    DrawerAction.INTKAL -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.MUTATION
    DrawerAction.NAKSHA -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.MAP
    DrawerAction.DESKTOP_FIT -> desktopViewport
    DrawerAction.SETTINGS -> currentRoute == ROUTE_GUIDE
    else -> false
}

fun drawerActionLabel(action: DrawerAction, strings: AppStrings): String = when (action) {
    DrawerAction.PORTAL_HOME -> strings.portalHomeShortcut
    DrawerAction.NAKAL -> strings.sectionChipNakal
    DrawerAction.INTKAL -> strings.sectionChipMutation
    DrawerAction.NAKSHA -> strings.sectionChipMap
    DrawerAction.REFRESH_SESSION -> strings.drawerRefreshSessionLabel
    DrawerAction.DESKTOP_FIT -> strings.drawerDesktopFitLabel
    DrawerAction.PRINT -> strings.drawerPrintLabel
    DrawerAction.PDF -> strings.drawerPdfLabel
    DrawerAction.ABOUT -> strings.drawerAboutLabel
    DrawerAction.RATE -> strings.drawerRateLabel
    DrawerAction.SHARE -> strings.drawerShareLabel
    DrawerAction.PRIVACY -> strings.drawerPrivacyLabel
    DrawerAction.SETTINGS -> strings.navSettings
}

fun resolveEdgeSwipeOpenTarget(progress: Float, velocityPxPerSec: Float): Boolean =
    velocityPxPerSec >= 280f || progress >= 0.12f

fun resolvePanelSwipeKeepOpen(progress: Float, velocityPxPerSec: Float): Boolean =
    when {
        velocityPxPerSec <= -350f -> false
        velocityPxPerSec >= 350f -> true
        else -> progress >= 0.72f
    }

private fun drawerActionIcon(action: DrawerAction): ImageVector = when (action) {
    DrawerAction.PORTAL_HOME -> Icons.Filled.Home
    DrawerAction.NAKAL -> Icons.Filled.Description
    DrawerAction.INTKAL -> Icons.Filled.SwapHoriz
    DrawerAction.NAKSHA -> Icons.Filled.LocationOn
    DrawerAction.REFRESH_SESSION -> Icons.Filled.Refresh
    DrawerAction.DESKTOP_FIT -> Icons.Filled.DesktopWindows
    DrawerAction.PRINT -> Icons.Filled.Print
    DrawerAction.PDF -> Icons.Filled.PictureAsPdf
    DrawerAction.ABOUT -> Icons.Filled.Info
    DrawerAction.RATE -> Icons.Filled.Star
    DrawerAction.SHARE -> Icons.Filled.Share
    DrawerAction.PRIVACY -> Icons.Filled.VerifiedUser
    DrawerAction.SETTINGS -> Icons.Filled.Settings
}

private val DrawerBgTop = Color(0xFF061D45)
private val DrawerBgMid = Color(0xFF062C68)
private val DrawerBgBottom = Color(0xFF063B83)
private val DrawerActiveStart = Color(0xFF12D8E8)
private val DrawerActiveEnd = Color(0xFF4BE8F5)
private val DrawerActiveInk = Color(0xFF051C3D)
private val DrawerRowSurface = Color(0xFF0B3F8A)
private val DrawerRowBorder = Color(0xFF1B57A8)
private val DrawerTurquoise = Color(0xFF12D8E8)

@Composable
fun JamabandiSwipeDrawerOverlay(
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    strings: AppStrings,
    currentRoute: String,
    currentSection: PortalSection,
    desktopViewport: Boolean,
    isCapturingPdf: Boolean,
    onAction: (DrawerAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    var isDraggingDrawer by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen, isDraggingDrawer) {
        if (!isDraggingDrawer) {
            progress.animateTo(
                targetValue = if (isOpen) 1f else 0f,
                animationSpec = tween(durationMillis = 220)
            )
        }
    }

    BackHandler(enabled = isOpen) {
        onOpenChange(false)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val drawerWidth = min(maxWidth * 0.84f, 340.dp)
        val drawerWidthPx = with(density) { drawerWidth.toPx().coerceAtLeast(1f) }

        if (progress.value > 0.005f || isDraggingDrawer || isOpen) {
            // Dimmed background scrim behind the drawer panel
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .background(Color(0xFF030E21).copy(alpha = 0.56f * progress.value))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = isOpen && !isDraggingDrawer,
                        onClickLabel = strings.drawerCloseDesc
                    ) {
                        onOpenChange(false)
                    }
                    .testTag("drawer_scrim")
            )

            // Left drawer panel with swipe-left-to-close support
            Surface(
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .zIndex(2f)
                    .offset { IntOffset((-drawerWidthPx * (1f - progress.value)).roundToInt(), 0) }
                    .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                    .border(
                        width = 1.dp,
                        color = DrawerTurquoise.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                    )
                    .pointerInput(drawerWidthPx) {
                        val velocityTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDraggingDrawer = true
                                velocityTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    val next = (progress.value + dragAmount / drawerWidthPx).coerceIn(0f, 1f)
                                    progress.snapTo(next)
                                }
                            },
                            onDragEnd = {
                                val velocityX = velocityTracker.calculateVelocity().x
                                val keepOpen = resolvePanelSwipeKeepOpen(progress.value, velocityX)
                                isDraggingDrawer = false
                                onOpenChange(keepOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (keepOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 200)
                                    )
                                }
                            },
                            onDragCancel = {
                                isDraggingDrawer = false
                                val keepOpen = isOpen && progress.value >= 0.5f
                                onOpenChange(keepOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (keepOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 180)
                                    )
                                }
                            }
                        )
                    }
                    .testTag("navigation_drawer_panel"),
                color = Color.Transparent,
                shadowElevation = 14.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(DrawerBgTop, DrawerBgMid, DrawerBgBottom)
                            )
                        )
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
                        )
                ) {
                    // Compact Branded Drawer Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF0877D1), DrawerTurquoise)
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalance,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.headerTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings.headerSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCDE2FF),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onOpenChange(false) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("drawer_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.drawerCloseDesc,
                                tint = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = Color(0xFF1F589E)
                    )

                    // Scrollable Menu Options + Footer
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        drawerOrderedPrimaryActions().forEach { action ->
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            val label = drawerActionLabel(action, strings)
                            val badgeText = when (action) {
                                DrawerAction.DESKTOP_FIT -> if (desktopViewport) {
                                    strings.drawerDesktopFitOnState
                                } else {
                                    strings.drawerDesktopFitOffState
                                }
                                else -> null
                            }

                            PrimaryDrawerCapsuleRow(
                                label = label,
                                icon = drawerActionIcon(action),
                                selected = selected,
                                badgeText = badgeText,
                                isBusy = action == DrawerAction.PDF && isCapturingPdf,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = Color(0xFF215CA6)
                        )

                        drawerOrderedSecondaryActions().forEach { action ->
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            SecondaryDrawerRow(
                                label = drawerActionLabel(action, strings),
                                icon = drawerActionIcon(action),
                                selected = selected,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Drawer Footer: strictly "Haryana Land Records"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = DrawerTurquoise.copy(alpha = 0.35f)
                            )
                            Text(
                                text = strings.drawerFooterText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFCCE3FF),
                                letterSpacing = 0.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = DrawerTurquoise.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }
        }

        // Dedicated 40.dp left-edge touch strip kept above WebView when drawer is closed
        // with systemGestureExclusion + velocity tracking so left-to-right swipes open cleanly
        // without fighting OS edge-back or shutting prematurely on quick flicks.
        if (!isOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(40.dp)
                    .zIndex(3f)
                    .systemGestureExclusion()
                    .testTag("drawer_edge_swipe_strip")
                    .pointerInput(drawerWidthPx) {
                        val velocityTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDraggingDrawer = true
                                velocityTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    val next = (progress.value + dragAmount / drawerWidthPx).coerceIn(0f, 1f)
                                    progress.snapTo(next)
                                }
                            },
                            onDragEnd = {
                                val velocityX = velocityTracker.calculateVelocity().x
                                val shouldOpen = resolveEdgeSwipeOpenTarget(progress.value, velocityX)
                                isDraggingDrawer = false
                                onOpenChange(shouldOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (shouldOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 200)
                                    )
                                }
                            },
                            onDragCancel = {
                                val velocityX = velocityTracker.calculateVelocity().x
                                val shouldOpen = resolveEdgeSwipeOpenTarget(progress.value, velocityX)
                                isDraggingDrawer = false
                                onOpenChange(shouldOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (shouldOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 180)
                                    )
                                }
                            }
                        )
                    }
            )
        }
    }
}

@Composable
private fun PrimaryDrawerCapsuleRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeText: String?,
    isBusy: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val backgroundBrush = if (selected) {
        Brush.horizontalGradient(listOf(DrawerActiveStart, DrawerActiveEnd))
    } else {
        Brush.horizontalGradient(
            listOf(
                DrawerRowSurface.copy(alpha = 0.85f),
                DrawerRowSurface.copy(alpha = 0.65f)
            )
        )
    }
    val contentTint = if (selected) DrawerActiveInk else Color.White
    val borderColor = if (selected) Color.White.copy(alpha = 0.65f) else DrawerRowBorder

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(brush = backgroundBrush, shape = shape)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .semantics {
                this.role = Role.Button
                this.selected = selected
                this.contentDescription = if (badgeText != null) "$label ($badgeText)" else label
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = contentTint
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(21.dp)
            )
        }

        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (badgeText != null) {
            Surface(
                shape = CircleShape,
                color = if (selected) DrawerActiveInk.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f),
                border = BorderStroke(
                    1.dp,
                    if (selected) DrawerActiveInk.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.25f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = contentTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentTint
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryDrawerRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val contentTint = if (selected) DrawerTurquoise else Color(0xFFF0F6FF)
    val bgColor = if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(bgColor, shape)
            .clickable(onClick = onClick)
            .semantics {
                this.role = Role.Button
                this.selected = selected
                this.contentDescription = label
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
