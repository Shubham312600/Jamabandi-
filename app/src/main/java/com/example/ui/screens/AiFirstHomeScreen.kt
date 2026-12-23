package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.PortalSection
import com.example.data.portal.PortalUrlPolicy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HomeNavyDeep = Color(0xFF041A42)
private val HomeNavyMid = Color(0xFF072D6B)
private val HomeRoyalBlue = Color(0xFF0B58B8)
private val HomeCyanGlow = Color(0xFF15E0F5)
private val HomeSoftSurface = Color(0xFFEAF3FF)
private val HomeTileBlue = Color(0xFF0B5AC2)
private val HomeCardBorderLight = Color(0xFFD0E3FA)
private val HomeInkNavy = Color(0xFF0A214A)
private val HomeMutedInk = Color(0xFF476082)
private val HomeSuccessGreen = Color(0xFF0DA85B)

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
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    var composerDraft by remember { mutableStateOf("") }
    var showSourceInfoDialog by remember { mutableStateOf(false) }

    val pageBg = if (isDark) Color(0xFF061124) else Color(0xFFDFEEFF)
    val cardBg = if (isDark) Color(0xFF0C1E3C) else Color(0xFFF3F8FF)
    val cardBorder = if (isDark) Color(0xFF1F3C6B) else HomeCardBorderLight
    val pillBg = if (isDark) Color(0xFF12284E) else Color.White
    val primaryInk = if (isDark) Color(0xFFF0F6FF) else HomeInkNavy
    val mutedInk = if (isDark) Color(0xFFA9C3E5) else HomeMutedInk

    if (showSourceInfoDialog) {
        AlertDialog(
            onDismissRequest = { showSourceInfoDialog = false },
            title = {
                Text(if (isHindi) "सुरक्षित एवं विश्वसनीय स्रोत" else "Secure & Official Source")
            },
            text = {
                Text(
                    if (isHindi) {
                        "यह एक स्वतंत्र ऐप है और आधिकारिक सरकारी ऐप नहीं है। लाइव रिकॉर्ड आधिकारिक हरियाणा जमाबंदी पोर्टल (jamabandi.nic.in) से मैन्युअल CAPTCHA के साथ लोड होते हैं। सहेजी गई PDF आपके डिवाइस पर सुरक्षित रहती हैं।"
                    } else {
                        "This app is an independent land-records companion and is not an official government app. Live records come from Haryana's official Jamabandi portal (jamabandi.nic.in) with manual user CAPTCHA entry. Imported documents and saved PDFs remain on your device."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSourceInfoDialog = false
                        val safe = PortalUrlPolicy.validatePortalUrl(PortalSection.PORTAL_HOME_URL)
                        if (safe != null) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
                            }
                        }
                    }
                ) {
                    Text(if (isHindi) "आधिकारिक पोर्टल खोलें" else "Open Official Portal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSourceInfoDialog = false }) {
                    Text(if (isHindi) "बंद करें" else "Close")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Haryana Land-Record Hero Banner
                item {
                    HeroAiBanner(
                        isHindi = isHindi,
                        onClick = {
                            onOpenAiChat(
                                if (isHindi) {
                                    "मैं अपने हरियाणा भूमि अभिलेख कैसे खोजूँ और समझूँ?"
                                } else {
                                    "How can I find and understand my Haryana land records?"
                                }
                            )
                        }
                    )
                }

                // 2. Jamabandi AI Assistant Card + 4 Quick-Action Tiles
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = if (isDark) 0.dp else 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ai_assistant_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) { onOpenAiChat(null) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Friendly offline vector AI robot avatar
                                AiRobotAvatar(modifier = Modifier.size(66.dp))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (isHindi) "जमाबंदी AI सहायक" else "Jamabandi AI Assistant",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = if (aiStatusReady) {
                                                Color(0xFFD5F7E5)
                                            } else if (isDark) {
                                                Color(0xFF1A335C)
                                            } else {
                                                Color(0xFFE3EEFB)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (aiStatusReady) HomeSuccessGreen else HomeRoyalBlue
                                                        )
                                                )
                                                Text(
                                                    text = aiStatusLabel,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (aiStatusReady) Color(0xFF0A6B3A) else primaryInk,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (isHindi) {
                                            "हिंदी, अंग्रेज़ी या हिंग्लिश में अपने भूमि रिकॉर्ड के बारे में पूछें"
                                        } else {
                                            "Ask anything about your land records in Hindi, English or Hinglish"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedInk,
                                        lineHeight = 16.sp
                                    )
                                }
                            }

                            // 4 Equal Quick-Action Tiles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HomeAiActionTile(
                                    icon = Icons.Filled.DocumentScanner,
                                    label = if (isHindi) "नकल\nनिकालें" else "Fetch\nNakal",
                                    pillBg = pillBg,
                                    borderColor = cardBorder,
                                    inkColor = primaryInk,
                                    testTag = "home_action_fetch_nakal",
                                    onClick = { onOpenSmartFetch(PortalSection.NAKAL) },
                                    modifier = Modifier.weight(1f)
                                )
                                HomeAiActionTile(
                                    icon = Icons.Filled.AutoAwesome,
                                    label = if (isHindi) "नकल\nपढ़ें" else "Read\nNakal",
                                    pillBg = pillBg,
                                    borderColor = cardBorder,
                                    inkColor = primaryInk,
                                    testTag = "home_action_read_nakal",
                                    onClick = onOpenAiNakal,
                                    modifier = Modifier.weight(1f)
                                )
                                HomeAiActionTile(
                                    icon = Icons.Filled.Balance,
                                    label = if (isHindi) "रिकॉर्ड\nतुलना" else "Compare\nRecords",
                                    pillBg = pillBg,
                                    borderColor = cardBorder,
                                    inkColor = primaryInk,
                                    testTag = "home_action_compare",
                                    onClick = onOpenAiNakal,
                                    modifier = Modifier.weight(1f)
                                )
                                HomeAiActionTile(
                                    icon = Icons.Filled.Forum,
                                    label = if (isHindi) "AI से\nपूछें" else "Ask\nAI",
                                    pillBg = pillBg,
                                    borderColor = cardBorder,
                                    inkColor = primaryInk,
                                    testTag = "home_action_ask_ai",
                                    onClick = { onOpenAiChat(null) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 3. Quick Access Card (2x3 rounded pill grid)
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = if (isDark) 0.dp else 2.dp,
                        modifier = Modifier.fillMaxWidth()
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
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = HomeRoyalBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (isHindi) "त्वरित पहुंच" else "Quick Access",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryInk
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(role = Role.Button) { onOpenAiTools() }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isHindi) "सभी देखें" else "View All",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HomeRoyalBlue
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = HomeRoyalBlue,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            QuickAccessRow(
                                leftIcon = Icons.Filled.Groups,
                                leftLabel = if (isHindi) "खेवट व खतौनी" else "Khewat & Khatauni",
                                onLeftClick = {
                                    onOpenAiChat(
                                        if (isHindi) "खेवट और खतौनी को आसान भाषा में समझाएं।"
                                        else "Explain Khewat and Khatauni in simple terms."
                                    )
                                },
                                rightIcon = Icons.Filled.CalendarMonth,
                                rightLabel = if (isHindi) "गिरदावरी" else "Girdawari",
                                onRightClick = { onOpenSmartFetch(PortalSection.GIRDAWARI) },
                                pillBg = pillBg,
                                borderColor = cardBorder,
                                inkColor = primaryInk
                            )

                            QuickAccessRow(
                                leftIcon = Icons.Filled.Sync,
                                leftLabel = if (isHindi) "इंतकाल विवरण" else "Mutation Details",
                                onLeftClick = { onOpenSmartFetch(PortalSection.MUTATION) },
                                rightIcon = Icons.AutoMirrored.Filled.MenuBook,
                                rightLabel = if (isHindi) "भूमि मार्गदर्शिका" else "Land Guide",
                                onRightClick = { onOpenAiTools() },
                                pillBg = pillBg,
                                borderColor = cardBorder,
                                inkColor = primaryInk
                            )

                            QuickAccessRow(
                                leftIcon = Icons.Filled.Public,
                                leftLabel = if (isHindi) "पोर्टल लॉगिन" else "Portal Login",
                                onLeftClick = onOpenWebPortal,
                                rightIcon = Icons.Filled.Person,
                                rightLabel = if (isHindi) "सरल नागरिक" else "Simple Citizen",
                                onRightClick = onOpenAiSimpleCitizen,
                                pillBg = pillBg,
                                borderColor = cardBorder,
                                inkColor = primaryInk
                            )
                        }
                    }
                }

                // 4. Secure & Trusted Official Source Banner
                item {
                    SecureTrustedBanner(
                        isHindi = isHindi,
                        onClick = { showSourceInfoDialog = true }
                    )
                }

                // 5. Recent Activity Section (real records only — honest empty state when empty)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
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
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = HomeRoyalBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isHindi) "हाल की गतिविधि" else "Recent Activity",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryInk
                                    )
                                }
                                if (recentRecords.isNotEmpty()) {
                                    Text(
                                        text = if (isHindi) "सभी देखें →" else "View All →",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HomeRoyalBlue,
                                        modifier = Modifier.clickable { onOpenRecord(recentRecords.first()) }
                                    )
                                }
                            }

                            if (recentRecords.isEmpty()) {
                                Text(
                                    text = if (isHindi) {
                                        "नकल निकालने या सहेजने के बाद आपकी हाल की गतिविधि यहाँ दिखाई देगी।"
                                    } else {
                                        "Your recent activity will appear here after you fetch or save a record."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mutedInk,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            } else {
                                val dateFmt = remember {
                                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                                }
                                recentRecords.take(3).forEach { rec ->
                                    val subParts = buildList {
                                        if (rec.village.isNotBlank()) add(
                                            if (isHindi) "गांव: ${rec.village}" else "Village: ${rec.village}"
                                        )
                                        add(dateFmt.format(Date(rec.savedAtMillis)))
                                    }
                                    Surface(
                                        onClick = { onOpenRecord(rec) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = pillBg,
                                        border = BorderStroke(1.dp, cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = HomeSuccessGreen,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = rec.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = primaryInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = subParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = mutedInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(HomeSoftSurface),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Description,
                                                    contentDescription = null,
                                                    tint = HomeRoyalBlue,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        // 6. Fixed AI Quick-Question Composer above shared Bottom Navigation
        Surface(
            color = if (isDark) Color(0xFF0A1B36) else Color(0xFFEAF3FF),
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_ai_composer")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onOpenAttachmentInAi,
                    shape = RoundedCornerShape(14.dp),
                    color = pillBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = if (isHindi) "फ़ाइल संलग्न करें" else "Attach document",
                            tint = HomeRoyalBlue,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (composerDraft.isEmpty()) {
                        Text(
                            text = if (isHindi) "खेवट, नकल, ज़मीन के बारे में पूछें..." else "Ask about Khewat, Nakal, Land...",
                            color = mutedInk,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = composerDraft,
                        onValueChange = { composerDraft = it },
                        singleLine = true,
                        textStyle = TextStyle(color = primaryInk, fontSize = 14.sp),
                        cursorBrush = SolidColor(HomeRoyalBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_composer_input")
                    )
                }

                Surface(
                    onClick = {
                        val trimmed = composerDraft.trim()
                        composerDraft = ""
                        onOpenAiChat(trimmed.ifBlank { null })
                    },
                    shape = CircleShape,
                    color = HomeRoyalBlue,
                    modifier = Modifier
                        .size(46.dp)
                        .testTag("home_composer_send")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (isHindi) "AI से पूछें" else "Send to AI",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAiBanner(
    isHindi: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.2.dp, HomeCyanGlow.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(HomeNavyDeep, HomeNavyMid, Color(0xFF0A4994))
                )
            )
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_hero_banner")
    ) {
        // Subtle bundled rural Haryana farmland background
        Image(
            painter = painterResource(id = R.drawable.img_hero_land_records_1797514267101),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(0.36f)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            HomeNavyDeep.copy(alpha = 0.92f),
                            HomeNavyMid.copy(alpha = 0.78f),
                            Color(0xFF07366E).copy(alpha = 0.35f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HaryanaOutlineGraphic(modifier = Modifier.size(width = 74.dp, height = 80.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isHindi) {
                        "आपके भूमि अभिलेख,\nअब AI के साथ और स्मार्ट"
                    } else {
                        "Your Land Records,\nNow Smarter with AI"
                    },
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = if (isHindi) "निकालें • समझें • विश्लेषण करें" else "Fetch • Understand • Analyze",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFD0EAFF)
                )
            }
        }
    }
}

@Composable
private fun HomeAiActionTile(
    icon: ImageVector,
    label: String,
    pillBg: Color,
    borderColor: Color,
    inkColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = pillBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 82.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = HomeTileBlue,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = inkColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickAccessRow(
    leftIcon: ImageVector,
    leftLabel: String,
    onLeftClick: () -> Unit,
    rightIcon: ImageVector,
    rightLabel: String,
    onRightClick: () -> Unit,
    pillBg: Color,
    borderColor: Color,
    inkColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickAccessPill(
            icon = leftIcon,
            label = leftLabel,
            pillBg = pillBg,
            borderColor = borderColor,
            inkColor = inkColor,
            onClick = onLeftClick,
            modifier = Modifier.weight(1f)
        )
        QuickAccessPill(
            icon = rightIcon,
            label = rightLabel,
            pillBg = pillBg,
            borderColor = borderColor,
            inkColor = inkColor,
            onClick = onRightClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickAccessPill(
    icon: ImageVector,
    label: String,
    pillBg: Color,
    borderColor: Color,
    inkColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = pillBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = HomeTileBlue,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                fontSize = 11.2.sp,
                fontWeight = FontWeight.Medium,
                color = inkColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = HomeRoyalBlue.copy(alpha = 0.7f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SecureTrustedBanner(
    isHindi: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, HomeCyanGlow.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(HomeNavyDeep, HomeNavyMid, Color(0xFF0B4E9D))
                )
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("home_secure_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(HomeCyanGlow.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = HomeCyanGlow,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindi) "सुरक्षित और विश्वसनीय" else "Secure & Trusted",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = if (isHindi) {
                        "आधिकारिक डेटा jamabandi.nic.in से"
                    } else {
                        "Official Data from jamabandi.nic.in"
                    },
                    fontSize = 11.2.sp,
                    color = Color(0xFFCFE6FF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CivicDomeLineArt(modifier = Modifier.size(width = 48.dp, height = 38.dp))
        }
    }
}

@Composable
private fun HaryanaOutlineGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.52f, h * 0.06f)
            lineTo(w * 0.60f, h * 0.10f)
            lineTo(w * 0.65f, h * 0.18f)
            lineTo(w * 0.74f, h * 0.20f)
            lineTo(w * 0.76f, h * 0.28f)
            lineTo(w * 0.69f, h * 0.35f)
            lineTo(w * 0.70f, h * 0.45f)
            lineTo(w * 0.74f, h * 0.52f)
            lineTo(w * 0.69f, h * 0.58f)
            lineTo(w * 0.61f, h * 0.58f)
            lineTo(w * 0.62f, h * 0.64f)
            lineTo(w * 0.70f, h * 0.68f)
            lineTo(w * 0.72f, h * 0.77f)
            lineTo(w * 0.65f, h * 0.82f)
            lineTo(w * 0.58f, h * 0.92f)
            lineTo(w * 0.50f, h * 0.90f)
            lineTo(w * 0.46f, h * 0.83f)
            lineTo(w * 0.38f, h * 0.82f)
            lineTo(w * 0.35f, h * 0.75f)
            lineTo(w * 0.41f, h * 0.71f)
            lineTo(w * 0.36f, h * 0.66f)
            lineTo(w * 0.26f, h * 0.62f)
            lineTo(w * 0.20f, h * 0.56f)
            lineTo(w * 0.21f, h * 0.47f)
            lineTo(w * 0.14f, h * 0.43f)
            lineTo(w * 0.08f, h * 0.36f)
            lineTo(w * 0.11f, h * 0.29f)
            lineTo(w * 0.21f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.29f)
            lineTo(w * 0.36f, h * 0.24f)
            lineTo(w * 0.42f, h * 0.20f)
            lineTo(w * 0.47f, h * 0.14f)
            close()
        }
        drawPath(path = path, color = HomeCyanGlow.copy(alpha = 0.22f))
        drawPath(
            path = path,
            color = HomeCyanGlow,
            style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun AiRobotAvatar(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Soft outer circle backdrop
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFC5F2FF), Color(0xFFEAF5FF)),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = w * 0.5f
            ),
            radius = w * 0.48f
        )
        drawCircle(
            color = HomeCyanGlow.copy(alpha = 0.55f),
            radius = w * 0.48f,
            style = Stroke(width = 2.5f)
        )
        // Antenna
        drawLine(
            color = Color(0xFF7CB8E8),
            start = Offset(w * 0.5f, h * 0.12f),
            end = Offset(w * 0.5f, h * 0.23f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        drawCircle(color = HomeCyanGlow, radius = w * 0.045f, center = Offset(w * 0.5f, h * 0.11f))
        // Shoulders/body
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.27f, h * 0.68f),
            size = Size(w * 0.46f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
        )
        drawCircle(color = HomeCyanGlow, radius = w * 0.04f, center = Offset(w * 0.5f, h * 0.78f))
        // Head
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.18f, h * 0.22f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.2f, w * 0.2f)
        )
        drawRoundRect(
            color = Color(0xFF9AC5EB),
            topLeft = Offset(w * 0.18f, h * 0.22f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.2f, w * 0.2f),
            style = Stroke(width = 2f)
        )
        // Visor screen
        drawRoundRect(
            color = HomeNavyDeep,
            topLeft = Offset(w * 0.25f, h * 0.30f),
            size = Size(w * 0.50f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
        )
        // Glowing cyan eyes
        drawRoundRect(
            color = HomeCyanGlow,
            topLeft = Offset(w * 0.33f, h * 0.39f),
            size = Size(w * 0.11f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        drawRoundRect(
            color = HomeCyanGlow,
            topLeft = Offset(w * 0.56f, h * 0.39f),
            size = Size(w * 0.11f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
    }
}

@Composable
private fun CivicDomeLineArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = HomeCyanGlow.copy(alpha = 0.85f)
        // Base
        drawLine(c, Offset(w * 0.05f, h * 0.90f), Offset(w * 0.95f, h * 0.90f), strokeWidth = 2.2f)
        drawRect(c, topLeft = Offset(w * 0.20f, h * 0.56f), size = Size(w * 0.60f, h * 0.34f), style = stroke)
        // Center dome
        val dome = Path().apply {
            moveTo(w * 0.30f, h * 0.56f)
            cubicTo(w * 0.30f, h * 0.24f, w * 0.70f, h * 0.24f, w * 0.70f, h * 0.56f)
        }
        drawPath(dome, color = c, style = stroke)
        drawLine(c, Offset(w * 0.50f, h * 0.10f), Offset(w * 0.50f, h * 0.26f), strokeWidth = 2.2f)
        // Arches
        drawLine(c, Offset(w * 0.38f, h * 0.90f), Offset(w * 0.38f, h * 0.70f), strokeWidth = 1.8f)
        drawLine(c, Offset(w * 0.62f, h * 0.90f), Offset(w * 0.62f, h * 0.70f), strokeWidth = 1.8f)
        // Side pillars
        drawLine(c, Offset(w * 0.12f, h * 0.90f), Offset(w * 0.12f, h * 0.44f), strokeWidth = 2f)
        drawLine(c, Offset(w * 0.88f, h * 0.90f), Offset(w * 0.88f, h * 0.44f), strokeWidth = 2f)
    }
}
