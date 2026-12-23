package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.PortalSection
import com.example.ui.components.AiRobotAvatar
import com.example.ui.components.FloatingPillToast
import com.example.ui.components.OnlineStatusPill
import com.example.ui.components.SkyRippleRing
import com.example.ui.components.SoftBlueBackgroundCurve
import com.example.ui.components.SoftBlueTokens
import com.example.ui.components.pressScale
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SkyRipple(val id: Int, val center: Offset)

@Composable
fun AiFirstHomeScreen(
    isHindi: Boolean,
    aiStatusLabel: String,
    aiStatusReady: Boolean,
    recentRecords: List<SavedRecordEntity>,
    onOpenAiChat: (prefillPrompt: String?) -> Unit,
    onOpenAiNakal: () -> Unit,
    onOpenAiTools: () -> Unit,
    onOpenAiSimpleCitizen: () -> Unit,
    onOpenSmartFetch: (PortalSection) -> Unit,
    onOpenWebPortal: () -> Unit,
    onOpenRecord: (SavedRecordEntity) -> Unit,
    onOpenAttachmentInAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Keep unused lambda parameters referenced cleanly to preserve API compatibility
    @Suppress("UNUSED_EXPRESSION")
    listOf(onOpenAiNakal, onOpenAiTools, onOpenAiSimpleCitizen, onOpenSmartFetch, onOpenWebPortal)

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    var composerDraft by remember { mutableStateOf("") }
    var showAllActivity by remember { mutableStateOf(false) }

    // Staggered entrance animation flag
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
    }

    // Easter egg states
    var robotTapCount by remember { mutableIntStateOf(0) }
    var lastRobotTapAt by remember { mutableLongStateOf(0L) }
    var robotCelebrate by remember { mutableStateOf(false) }
    var namasteToast by remember { mutableStateOf<String?>(null) }
    var sonarBurstId by remember { mutableIntStateOf(0) }
    var sendLaunchId by remember { mutableIntStateOf(0) }
    var rippleSeq by remember { mutableIntStateOf(0) }
    var activeRipple by remember { mutableStateOf<SkyRipple?>(null) }

    LaunchedEffect(robotCelebrate) {
        if (robotCelebrate) {
            delay(2500)
            robotCelebrate = false
            namasteToast = null
        }
    }

    LaunchedEffect(activeRipple?.id) {
        val currentId = activeRipple?.id ?: return@LaunchedEffect
        delay(860)
        if (activeRipple?.id == currentId) {
            activeRipple = null
        }
    }

    val sendGlide = remember { Animatable(0f) }
    LaunchedEffect(sendLaunchId) {
        if (sendLaunchId > 0) {
            sendGlide.snapTo(0f)
            sendGlide.animateTo(18f, tween(130, easing = FastOutSlowInEasing))
            sendGlide.snapTo(-10f)
            sendGlide.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
        }
    }

    val bgBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(SoftBlueTokens.DarkSkyTop, SoftBlueTokens.DarkSkyMid, SoftBlueTokens.DarkSkyBottom)
        } else {
            listOf(SoftBlueTokens.SkyTop, SoftBlueTokens.SkyMid, SoftBlueTokens.SkyBottom)
        }
    )
    val cardBg = if (isDark) SoftBlueTokens.DarkCardBg else SoftBlueTokens.CardBg
    val cardBorder = if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.CardBorder
    val primaryInk = if (isDark) Color.White else SoftBlueTokens.Navy
    val bodyInk = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.BodyInk
    val mutedInk = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.MutedInk
    val accentInk = if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent

    val canSend = composerDraft.trim().isNotEmpty()
    val visibleRecent = remember(recentRecords) { recentRecords.take(3) }

    fun submitComposer() {
        val clean = composerDraft.trim()
        if (clean.isEmpty()) return
        sendLaunchId += 1
        composerDraft = ""
        onOpenAiChat(clean)
    }

    fun handleRobotTap() {
        val now = System.currentTimeMillis()
        robotTapCount = if (now - lastRobotTapAt > 1400L) 1 else robotTapCount + 1
        lastRobotTapAt = now
        if (robotTapCount >= 3) {
            robotTapCount = 0
            robotCelebrate = true
            namasteToast = if (isHindi) {
                "नमस्ते! आज क्या भूमि रिकॉर्ड देखें?"
            } else {
                "Namaste! Ready to explore your land records."
            }
        } else {
            onOpenAiChat(null)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .imePadding()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        rippleSeq += 1
                        activeRipple = SkyRipple(id = rippleSeq, center = offset)
                    }
                )
            }
    ) {
        SoftBlueBackgroundCurve(isDark = isDark)

        activeRipple?.let { ripple ->
            SkyRippleRing(
                center = ripple.center,
                burstId = ripple.id
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Exact minimal Home content: AI Assistant card + Recent Activity card only
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Jamabandi AI Assistant Card
                    item {
                        SafeSafeVisibility(
                            visible = entered,
                            enter = fadeIn(tween(260)) + slideInVertically(tween(300)) { it / 8 }
                        ) {
                            val cardInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, cardBorder),
                                shadowElevation = if (isDark) 0.dp else 5.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(cardInteraction, 0.985f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable(
                                        interactionSource = cardInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = { onOpenAiChat(null) }
                                    )
                                    .testTag("home_ai_assistant_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                                ) {
                                    // Friendly glossy robot avatar (3x fast tap Easter egg)
                                    AiRobotAvatar(
                                        celebrate = robotCelebrate,
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(CircleShape)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { handleRobotTap() }
                                            .testTag("home_robot_avatar")
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (isHindi) "जमाबंदी AI सहायक" else "Jamabandi AI Assistant",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = primaryInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 6.dp)
                                            )
                                            OnlineStatusPill(
                                                label = aiStatusLabel,
                                                isOnline = aiStatusReady,
                                                sonarBurstId = sonarBurstId,
                                                isDark = isDark,
                                                onClick = { sonarBurstId += 1 },
                                                modifier = Modifier.testTag("home_ai_status_chip")
                                            )
                                        }

                                        Text(
                                            text = if (isHindi) {
                                                "हिंदी, अंग्रेज़ी या हिंग्लिश में अपने भूमि रिकॉर्ड के बारे में पूछें"
                                            } else {
                                                "Ask anything about your land records in Hindi, English or Hinglish"
                                            },
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = bodyInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Recent Activity Card
                    item {
                        SafeSafeVisibility(
                            visible = entered,
                            enter = fadeIn(tween(300, delayMillis = 70)) +
                                slideInVertically(tween(340, delayMillis = 70)) { it / 6 }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, cardBorder),
                                shadowElevation = if (isDark) 0.dp else 5.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_recent_activity_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.History,
                                                contentDescription = null,
                                                tint = accentInk,
                                                modifier = Modifier.size(21.dp)
                                            )
                                            Text(
                                                text = if (isHindi) "हाल की गतिविधि" else "Recent Activity",
                                                fontSize = 16.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = primaryInk
                                            )
                                        }

                                        val viewAllInteraction = remember { MutableInteractionSource() }
                                        Row(
                                            modifier = Modifier
                                                .pressScale(viewAllInteraction, 0.94f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(
                                                    interactionSource = viewAllInteraction,
                                                    indication = null,
                                                    role = Role.Button,
                                                    onClick = { showAllActivity = true }
                                                )
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                                .testTag("home_recent_view_all"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = if (isHindi) "सभी देखें" else "View All",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentInk
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = accentInk,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }

                                    if (visibleRecent.isEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = if (isDark) SoftBlueTokens.DarkRowBg else Color(0xFFF4FAFF),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isDark) SoftBlueTokens.DarkRowBorder else Color(0xFFE1F1FA)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (isHindi) "अभी कोई हालिया गतिविधि नहीं है" else "No recent activity yet",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = mutedInk,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                            )
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            visibleRecent.forEach { rec ->
                                                HomeActivityRow(
                                                    record = rec,
                                                    isHindi = isHindi,
                                                    isDark = isDark,
                                                    onClick = { onOpenRecord(rec) }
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

            // 3. Fixed Soft Blue Bottom AI Query Composer (above 4-tab white bottom bar)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("home_ai_composer"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val attachInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .pressScale(attachInteraction, 0.91f)
                            .shadow(
                                elevation = if (isDark) 0.dp else 5.dp,
                                shape = CircleShape,
                                ambientColor = SoftBlueTokens.Navy.copy(alpha = 0.12f),
                                spotColor = SoftBlueTokens.Navy.copy(alpha = 0.12f)
                            )
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF102747) else Color.White.copy(alpha = 0.96f))
                            .border(
                                1.dp,
                                if (isDark) Color(0xFF244670) else SoftBlueTokens.CardBorder,
                                CircleShape
                            )
                            .clickable(
                                interactionSource = attachInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = if (isHindi) "फ़ाइल संलग्न करें" else "Attach document",
                                onClick = onOpenAttachmentInAi
                            )
                            .testTag("home_composer_attach"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = if (isHindi) "फ़ाइल संलग्न करें" else "Attach document",
                            tint = accentInk,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(-12f)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF102747) else Color.White.copy(alpha = 0.96f),
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color(0xFF244670) else Color(0xFFBEE0F4)
                        ),
                        shadowElevation = if (isDark) 0.dp else 6.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 18.dp, end = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (composerDraft.isEmpty()) {
                                    Text(
                                        text = if (isHindi) {
                                            "खेवट, नकल, ज़मीन के बारे में पूछें..."
                                        } else {
                                            "Ask about Khewat, Nakal, Land..."
                                        },
                                        color = if (isDark) Color(0xFF89A8C7) else Color(0xFF6B8AA3),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = composerDraft,
                                    onValueChange = { composerDraft = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = primaryInk,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(accentInk),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(onSend = { submitComposer() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_composer_input")
                                )
                            }

                            val sendInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .pressScale(sendInteraction, 0.9f)
                                    .alpha(if (canSend) 1f else 0.55f)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                SoftBlueTokens.AccentBright,
                                                SoftBlueTokens.AccentDeep
                                            )
                                        )
                                    )
                                    .clickable(
                                        enabled = canSend,
                                        interactionSource = sendInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = { submitComposer() }
                                    )
                                    .testTag("home_composer_send"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = if (isHindi) "AI को भेजें" else "Send to AI",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            translationX = sendGlide.value
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Easter egg floating pill toast ("Namaste!")
        FloatingPillToast(
            message = namasteToast,
            isDark = isDark,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
        )

        // View All Recent Activity Modal (real persisted records only)
        if (showAllActivity) {
            Dialog(onDismissRequest = { showAllActivity = false }) {
                var modalVisible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { modalVisible = true }
                SafeSafeVisibility(
                    visible = modalVisible,
                    enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.93f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (isDark) Color(0xFF0D2140) else Color.White,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = accentInk,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (isHindi) "सभी हाल की गतिविधि" else "All Recent Activity",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryInk
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { showAllActivity = false },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = if (isHindi) "बंद करें" else "Close",
                                        tint = mutedInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.DividerIce
                            )

                            if (recentRecords.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isDark) Color(0xFF17355B) else Color(0xFFE5F4FE)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.History,
                                            contentDescription = null,
                                            tint = accentInk,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isHindi) "अभी कोई गतिविधि नहीं है" else "No recent activity yet",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryInk
                                    )
                                    Text(
                                        text = if (isHindi) {
                                            "जब आप कोई नकल निकालेंगे या रिकॉर्ड सहेजेंगे, वह यहाँ दिखाई देगा।"
                                        } else {
                                            "Fetched Nakals and saved records will appear here automatically."
                                        },
                                        fontSize = 12.sp,
                                        color = mutedInk,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(recentRecords, key = { it.id }) { rec ->
                                        HomeActivityRow(
                                            record = rec,
                                            isHindi = isHindi,
                                            isDark = isDark,
                                            onClick = {
                                                showAllActivity = false
                                                onOpenRecord(rec)
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeActivityRow(
    record: SavedRecordEntity,
    isHindi: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val dateLabel = remember(record.savedAtMillis) {
        runCatching {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(record.savedAtMillis))
        }.getOrDefault("")
    }
    val detailLine = buildString {
        if (record.village.isNotBlank()) {
            append(if (isHindi) "गांव: ${record.village}" else "Village: ${record.village}")
        }
        if (isNotEmpty() && dateLabel.isNotBlank()) {
            append(" • ")
        }
        append(dateLabel)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) SoftBlueTokens.DarkRowBg else SoftBlueTokens.RowBg,
        border = BorderStroke(
            1.dp,
            if (isDark) SoftBlueTokens.DarkRowBorder else SoftBlueTokens.RowBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(SoftBlueTokens.SuccessCircle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title.ifBlank {
                        if (isHindi) "जमाबंदी रिकॉर्ड" else "Jamabandi Record"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color.White else SoftBlueTokens.Navy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detailLine.isNotBlank()) {
                    Text(
                        text = detailLine,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.MutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDark) Color(0xFF183C66) else SoftBlueTokens.DocCircleBg
                    )
                    .border(
                        1.dp,
                        if (isDark) Color(0xFF2B5889) else SoftBlueTokens.DocCircleBorder,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Description,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFF66C4FF) else SoftBlueTokens.Accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}


@Composable
private fun SafeSafeVisibility(
    visible: Boolean,
    enter: EnterTransition,
    exit: ExitTransition = ExitTransition.None,
    content: @Composable () -> Unit
) {
    SafeVisibility(
        visible = visible,
        enter = enter,
        exit = exit
    ) {
        content()
    }
}


@Composable
private fun SafeVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition,
    exit: ExitTransition,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        content = content
    )
}
