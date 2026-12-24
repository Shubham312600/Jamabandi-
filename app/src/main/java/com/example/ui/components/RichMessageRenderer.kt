package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.RichBlock
import com.example.ai.RichParsedResponse
import com.example.ai.RichResponseParser
import com.example.ai.RichTextSpan
import kotlin.math.abs

/**
 * Native Jetpack Compose ChatGPT-style Rich Response Renderer.
 * Renders typed RichBlocks with the Jamabandi soft-blue palette and Devanagari-safe line spacing.
 */
@Suppress("DEPRECATION")
@Composable
fun RichMessageContent(
    rawText: String,
    isDark: Boolean,
    isHindi: Boolean,
    onCopyFeedback: (String) -> Unit = {},
    parsedOverride: RichParsedResponse? = null,
    modifier: Modifier = Modifier
) {
    val parsed = parsedOverride ?: remember(rawText) {
        runCatching { RichResponseParser.parse(rawText) }.getOrElse {
            RichParsedResponse(blocks = listOf(RichBlock.FallbackText(rawText)))
        }
    }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val primaryInk = if (isDark) Color.White else SoftBlueTokens.Navy
    val bodyInk = if (isDark) Color(0xFFDCEEFF) else Color(0xFF123D5E)
    val mutedInk = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.MutedInk
    val accentInk = if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent
    val surfaceBg = if (isDark) Color(0xFF102747) else Color(0xFFF5FBFF)
    val borderCol = if (isDark) SoftBlueTokens.DarkCardBorder else Color(0xFFCDE5F6)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        parsed.blocks.forEach { block ->
            when (block) {
                is RichBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 16.sp
                        2 -> 14.5.sp
                        else -> 13.sp
                    }
                    Text(
                        text = block.text,
                        fontSize = size,
                        lineHeight = size * 1.35f,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (block.level == 1) primaryInk else accentInk
                    )
                }

                is RichBlock.Paragraph -> {
                    RichSpanText(
                        spans = block.spans,
                        baseColor = bodyInk,
                        codeBg = if (isDark) Color(0xFF1B3558) else Color(0xFFE3F2FD),
                        linkColor = accentInk,
                        onOpenHttpsUrl = { url ->
                            if (RichResponseParser.isSafeHttpsUrl(url)) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        }
                    )
                }

                is RichBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.items.forEach { itemSpans ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(accentInk)
                                )
                                RichSpanText(
                                    spans = itemSpans,
                                    baseColor = bodyInk,
                                    codeBg = if (isDark) Color(0xFF1B3558) else Color(0xFFE3F2FD),
                                    linkColor = accentInk,
                                    modifier = Modifier.weight(1f),
                                    onOpenHttpsUrl = { url ->
                                        if (RichResponseParser.isSafeHttpsUrl(url)) {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                is RichBlock.NumberedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.items.forEachIndexed { idx, itemSpans ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentInk,
                                    modifier = Modifier.widthIn(min = 18.dp)
                                )
                                RichSpanText(
                                    spans = itemSpans,
                                    baseColor = bodyInk,
                                    codeBg = if (isDark) Color(0xFF1B3558) else Color(0xFFE3F2FD),
                                    linkColor = accentInk,
                                    modifier = Modifier.weight(1f),
                                    onOpenHttpsUrl = { url ->
                                        if (RichResponseParser.isSafeHttpsUrl(url)) {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                is RichBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(surfaceBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(42.dp)
                                .background(accentInk)
                        )
                        Text(
                            text = block.text,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            fontStyle = FontStyle.Italic,
                            color = mutedInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                is RichBlock.Callout -> {
                    val (bg, border, tint, icon) = when (block.variant) {
                        "warning" -> QuadStyle(
                            if (isDark) Color(0xFF33260F) else Color(0xFFFFFBEB),
                            Color(0xFFF59E0B).copy(alpha = 0.45f),
                            Color(0xFFB45309),
                            Icons.Filled.Warning
                        )
                        "danger" -> QuadStyle(
                            if (isDark) Color(0xFF36171C) else Color(0xFFFFF1F2),
                            Color(0xFFEF4444).copy(alpha = 0.45f),
                            Color(0xFFDC2626),
                            Icons.Filled.ErrorOutline
                        )
                        "success" -> QuadStyle(
                            if (isDark) Color(0xFF103324) else Color(0xFFECFDF5),
                            Color(0xFF10B981).copy(alpha = 0.45f),
                            Color(0xFF047857),
                            Icons.Filled.CheckCircle
                        )
                        else -> QuadStyle(
                            if (isDark) SoftBlueTokens.DarkNoteBg else SoftBlueTokens.NoteBg,
                            if (isDark) SoftBlueTokens.DarkNoteBorder else SoftBlueTokens.NoteBorder,
                            accentInk,
                            Icons.Filled.Info
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        border = BorderStroke(1.dp, border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                Text(block.title, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = tint)
                                Text(block.body, fontSize = 11.8.sp, lineHeight = 16.5.sp, color = bodyInk)
                            }
                        }
                    }
                }

                is RichBlock.Divider -> {
                    HorizontalDivider(color = borderCol)
                }

                is RichBlock.Table -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) Color(0xFF0F2442) else Color.White,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isDark) Color(0xFF17365E) else Color(0xFFE6F4FD))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = block.title ?: if (isHindi) "तालिका" else "Data Table",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            val tsv = buildString {
                                                appendLine(block.columns.joinToString("\t"))
                                                block.rows.forEach { appendLine(it.joinToString("\t")) }
                                            }.trim()
                                            clipboard.setText(AnnotatedString(tsv))
                                            onCopyFeedback(if (isHindi) "तालिका कॉपी की गई" else "Table copied")
                                        }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy table", tint = accentInk, modifier = Modifier.size(12.dp))
                                    Text(if (isHindi) "कॉपी" else "Copy", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accentInk)
                                }
                            }
                            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                // Header row
                                Row(
                                    modifier = Modifier
                                        .background(if (isDark) Color(0xFF132E52) else Color(0xFFF0F8FE))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    block.columns.forEach { col ->
                                        Text(
                                            text = col,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryInk,
                                            modifier = Modifier.widthIn(min = 84.dp, max = 160.dp)
                                        )
                                    }
                                }
                                block.rows.forEachIndexed { rIdx, row ->
                                    HorizontalDivider(color = borderCol.copy(alpha = 0.65f))
                                    Row(
                                        modifier = Modifier
                                            .background(
                                                if (rIdx % 2 == 1) {
                                                    if (isDark) Color(0xFF102847) else Color(0xFFF8FCFF)
                                                } else Color.Transparent
                                            )
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        row.forEach { cell ->
                                            Text(
                                                text = cell,
                                                fontSize = 11.5.sp,
                                                lineHeight = 15.5.sp,
                                                color = bodyInk,
                                                modifier = Modifier.widthIn(min = 84.dp, max = 160.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is RichBlock.InfoCard -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = surfaceBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(block.title, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = primaryInk)
                            if (!block.subtitle.isNullOrBlank()) {
                                Text(block.subtitle, fontSize = 11.sp, color = mutedInk)
                            }
                            HorizontalDivider(color = borderCol.copy(alpha = 0.6f))
                            block.fields.forEach { f ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = f.label,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = mutedInk,
                                        modifier = Modifier.widthIn(min = 80.dp, max = 130.dp)
                                    )
                                    Text(
                                        text = f.value,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryInk,
                                        modifier = Modifier.weight(1f).padding(start = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                is RichBlock.MetricCard -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = surfaceBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(block.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = mutedInk)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(block.value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = accentInk)
                                if (!block.unit.isNullOrBlank()) {
                                    Text(block.unit, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = mutedInk, modifier = Modifier.padding(bottom = 2.dp))
                                }
                            }
                            if (!block.caption.isNullOrBlank()) {
                                Text(block.caption, fontSize = 10.5.sp, color = mutedInk)
                            }
                        }
                    }
                }

                is RichBlock.Chart -> {
                    val maxVal = block.points.maxOfOrNull { abs(it.value) }?.takeIf { it > 0.0 } ?: 1.0
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = surfaceBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = block.title + if (block.unit.isNotBlank()) " (${block.unit})" else "",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryInk
                            )
                            block.points.forEach { pt ->
                                val ratio = (abs(pt.value) / maxVal).toFloat().coerceIn(0.03f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(pt.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = bodyInk)
                                        Text(
                                            text = "${formatMetric(pt.value)} ${pt.unit}".trim(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryInk
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isDark) Color(0xFF1A3A63) else Color(0xFFD9EEF9))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(ratio)
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(accentInk)
                                        )
                                    }
                                }
                            }
                            if (!block.summary.isNullOrBlank()) {
                                Text(block.summary, fontSize = 10.5.sp, color = mutedInk)
                            }
                        }
                    }
                }

                is RichBlock.Workflow -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = surfaceBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!block.title.isNullOrBlank()) {
                                Text(block.title, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = primaryInk)
                            }
                            block.steps.forEachIndexed { idx, stepText ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(accentInk),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                    }
                                    Text(
                                        text = stepText,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = bodyInk,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                is RichBlock.Timeline -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = surfaceBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!block.title.isNullOrBlank()) {
                                Text(block.title, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = primaryInk)
                            }
                            block.events.forEach { (timeLabel, desc) ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                    Text(timeLabel, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = accentInk, modifier = Modifier.widthIn(min = 56.dp))
                                    Text(desc, fontSize = 11.5.sp, lineHeight = 16.sp, color = bodyInk, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                is RichBlock.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) Color(0xFF0A1628) else Color(0xFF0F2744),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(block.language ?: "code", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF93C5FD))
                                Text(
                                    text = if (isHindi) "कॉपी करें" else "Copy",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            clipboard.setText(AnnotatedString(block.code))
                                            onCopyFeedback(if (isHindi) "कोड कॉपी किया गया" else "Code copied")
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = block.code,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = Color(0xFFE2F1FF),
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                            )
                        }
                    }
                }

                is RichBlock.SourceBadge -> {
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF132E52) else Color(0xFFEAF6FD),
                        border = BorderStroke(1.dp, borderCol)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = accentInk, modifier = Modifier.size(12.dp))
                            Text(
                                text = block.label + (block.page?.let { " • p.$it" }.orEmpty()),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = mutedInk
                            )
                        }
                    }
                }

                is RichBlock.Disclaimer -> {
                    Text(
                        text = block.text,
                        fontSize = 10.5.sp,
                        lineHeight = 14.5.sp,
                        fontStyle = FontStyle.Italic,
                        color = mutedInk
                    )
                }

                is RichBlock.FallbackText -> {
                    Text(
                        text = block.text,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = bodyInk
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun RichSpanText(
    spans: List<RichTextSpan>,
    baseColor: Color,
    codeBg: Color,
    linkColor: Color,
    onOpenHttpsUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val annotated = remember(spans, baseColor, codeBg, linkColor) {
        buildAnnotatedString {
            spans.forEach { span ->
                val start = length
                append(span.text)
                val end = length
                if (end > start) {
                    val style = SpanStyle(
                        color = if (span.href != null) linkColor else baseColor,
                        fontWeight = if (span.bold) FontWeight.ExtraBold else FontWeight.Medium,
                        fontStyle = if (span.italic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = when {
                            span.href != null -> TextDecoration.Underline
                            span.strike -> TextDecoration.LineThrough
                            else -> TextDecoration.None
                        },
                        fontFamily = if (span.code) FontFamily.Monospace else FontFamily.Default,
                        background = if (span.code) codeBg else Color.Transparent
                    )
                    addStyle(style, start, end)
                    if (span.href != null) {
                        addStringAnnotation("URL", span.href, start, end)
                    }
                }
            }
        }
    }
    ClickableText(
        text = annotated,
        style = TextStyle(
            color = baseColor,
            fontSize = 13.sp,
            lineHeight = 19.5.sp
        ),
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations("URL", offset, offset)
                .firstOrNull()?.let { ann -> onOpenHttpsUrl(ann.item) }
        }
    )
}

private data class QuadStyle(
    val bg: Color,
    val border: Color,
    val tint: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun formatMetric(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.2f", value)
}
