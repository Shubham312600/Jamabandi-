package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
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
import com.example.i18n.AppStrings

private val HeaderStartNavy = Color(0xFF041738)
private val HeaderMidNavy = Color(0xFF062B69)
private val HeaderEndRoyal = Color(0xFF074294)
private val HeaderButtonTop = Color(0xFF1490F0)
private val HeaderButtonBottom = Color(0xFF064DA3)
private val HeaderButtonBlue = Color(0xFF0877D1)
private val TurquoiseAccent = Color(0xFF12D8E8)
private val SubtitleIce = Color(0xFFCDE2FF)
private val BottomInactiveIce = Color(0xFFB4CBE8)

data class AppBottomDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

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
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(HeaderStartNavy, HeaderMidNavy, HeaderEndRoyal),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 220f)
                )
            )
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        TurquoiseAccent.copy(alpha = 0.09f),
                        Color.Transparent,
                        TurquoiseAccent.copy(alpha = 0.14f)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Circular gradient Back Button with cyan border & pressed animation
            HeaderGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = backContentDescription,
                shape = CircleShape,
                enabled = canNavigateBack,
                testTag = "header_back_button",
                onClick = onBackClick
            )

            // App Branding: Civic Emblem Seal + Divider + Jamabandi / Haryana Land Record Documents
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .shadow(elevation = 3.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF0A4DA2), HeaderStartNavy)
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = TurquoiseAccent.copy(alpha = 0.65f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    TurquoiseAccent.copy(alpha = 0.65f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = SubtitleIce,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Rounded-square gradient Home Button with cyan border & pressed animation
            HeaderGlassIconButton(
                icon = Icons.Filled.Home,
                contentDescription = homeContentDescription,
                shape = RoundedCornerShape(12.dp),
                enabled = true,
                testTag = "header_home_button",
                onClick = onHomeClick
            )

            // Matching Rounded-square gradient Menu Button (same dimensions & styling as Home)
            HeaderGlassIconButton(
                icon = Icons.Filled.Menu,
                contentDescription = menuContentDescription,
                shape = RoundedCornerShape(12.dp),
                enabled = true,
                testTag = "header_menu_button",
                onClick = onMenuClick
            )
        }

        // Thin cyan bottom border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            HeaderButtonBlue.copy(alpha = 0.75f),
                            TurquoiseAccent,
                            HeaderButtonBlue.copy(alpha = 0.75f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun HeaderGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    shape: Shape,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "header_button_scale"
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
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
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (enabled) 4.dp else 0.dp,
                    shape = shape,
                    ambientColor = TurquoiseAccent.copy(alpha = 0.35f),
                    spotColor = TurquoiseAccent.copy(alpha = 0.45f)
                )
                .clip(shape)
                .background(
                    brush = if (enabled) {
                        Brush.verticalGradient(
                            colors = listOf(HeaderButtonTop, HeaderButtonBottom)
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.10f),
                                Color.White.copy(alpha = 0.05f)
                            )
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (enabled) {
                        TurquoiseAccent.copy(alpha = 0.65f)
                    } else {
                        Color.White.copy(alpha = 0.16f)
                    },
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = if (enabled) 1f else 0.40f),
                modifier = Modifier.size(20.dp)
            )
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(HeaderStartNavy, HeaderEndRoyal)
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            HeaderButtonBlue.copy(alpha = 0.6f),
                            TurquoiseAccent.copy(alpha = 0.85f),
                            HeaderButtonBlue.copy(alpha = 0.6f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { dest ->
                val isSelected = currentRoute == dest.route
                val itemShape = RoundedCornerShape(16.dp)
                val bgBrush = if (isSelected) {
                    Brush.horizontalGradient(
                        colors = listOf(TurquoiseAccent, HeaderButtonBlue)
                    )
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.Transparent)
                    )
                }

                if (destinations.size >= 3) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .clip(itemShape)
                            .background(brush = bgBrush, shape = itemShape)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.35f),
                                        shape = itemShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectDestination(dest.route) }
                            .semantics {
                                this.role = Role.Tab
                                this.selected = isSelected
                                this.contentDescription = dest.label
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag(dest.tag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = null,
                            tint = if (isSelected) Color.White else BottomInactiveIce,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else BottomInactiveIce,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(itemShape)
                            .background(brush = bgBrush, shape = itemShape)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.35f),
                                        shape = itemShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectDestination(dest.route) }
                            .semantics {
                                this.role = Role.Tab
                                this.selected = isSelected
                                this.contentDescription = dest.label
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag(dest.tag),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = null,
                            tint = if (isSelected) Color.White else BottomInactiveIce,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else BottomInactiveIce,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = HeaderStartNavy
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
                    selectedIconColor = HeaderStartNavy,
                    selectedTextColor = TurquoiseAccent,
                    indicatorColor = TurquoiseAccent,
                    unselectedIconColor = BottomInactiveIce,
                    unselectedTextColor = BottomInactiveIce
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
