package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Soft Blue visual tokens synced to the approved Home & AI Chat reference screens
object SoftBlueTokens {
    val SkyTop = Color(0xFFD5F0FD)
    val SkyMid = Color(0xFFE5F6FE)
    val SkyBottom = Color(0xFFDCF2FD)
    val HeaderTop = Color(0xFFD5F0FD)
    val HeaderMid = Color(0xFFDDF3FF)
    val HeaderBottom = Color(0xFFCBEBFB)
    val CardBg = Color(0xF2FFFFFF)
    val CardBorder = Color(0xFFC6E4F5)
    val RowBg = Color(0xFFF1F9FF)
    val RowBorder = Color(0xFFDCF0FA)
    val Navy = Color(0xFF003C71)
    val BodyInk = Color(0xFF0A4675)
    val MutedInk = Color(0xFF376385)
    val SubtleInk = Color(0xFF54758A)
    val Accent = Color(0xFF007CE0)
    val AccentBright = Color(0xFF1B9BF7)
    val AccentDeep = Color(0xFF0069D9)
    val EmblemBlue = Color(0xFF0B5CA8)
    val CyanGlow = Color(0xFF52EEFF)
    val UserBubbleBg = Color(0xFFD9F1FE)
    val UserBubbleBorder = Color(0xFF9ED5F6)
    val NoteBg = Color(0xFFE3F3FD)
    val NoteBorder = Color(0xFFC8E5F4)
    val OnlineBg = Color(0xFFD9F8E5)
    val OnlineBorder = Color(0xFFBCEBD0)
    val OnlineInk = Color(0xFF0E8F47)
    val OnlineDot = Color(0xFF12B75A)
    val OfflineBg = Color(0xFFFDEEEF)
    val OfflineBorder = Color(0xFFF2C7CB)
    val OfflineInk = Color(0xFFB8323E)
    val OfflineDot = Color(0xFFD9535D)
    val CheckingBg = Color(0xFFE8F5FE)
    val CheckingBorder = Color(0xFFCFE4F6)
    val CheckingInk = Color(0xFF1A5888)
    val CheckingDot = Color(0xFF2C8CE0)
    val SuccessCircle = Color(0xFF0EB05B)
    val DocCircleBg = Color(0xFFCFEBFD)
    val DocCircleBorder = Color(0xFFB5E0FA)
    val DividerIce = Color(0xFFDCEEF9)
    val BadgeRed = Color(0xFFE53935)

    // Dark theme counterparts preserving contrast & brand unity
    val DarkSkyTop = Color(0xFF06152B)
    val DarkSkyMid = Color(0xFF081D3A)
    val DarkSkyBottom = Color(0xFF071831)
    val DarkCardBg = Color(0xF20D2140)
    val DarkCardBorder = Color(0xFF1E3B63)
    val DarkRowBg = Color(0xFF112A4A)
    val DarkRowBorder = Color(0xFF1E3B63)
    val DarkUserBubbleBg = Color(0xFF143B68)
    val DarkUserBubbleBorder = Color(0xFF2D679D)
    val DarkNoteBg = Color(0xFF122D4E)
    val DarkNoteBorder = Color(0xFF244D7A)
    val DarkMutedInk = Color(0xFFA9C6E4)
    val DarkAccentLight = Color(0xFF55BEFF)
    val AssistantBubbleBg = Color(0xFFCBE6FB)
    val DarkAssistantBubbleBg = Color(0xFF14355E)
    val UserPillStart = Color(0xFF0074E0)
    val UserPillEnd = Color(0xFF0064D0)
}

fun isNamasteGreeting(text: String): Boolean {
    val normalized = text.trim().lowercase()
    return normalized.contains("namaste") ||
        normalized.contains("namaskar") ||
        text.contains("नमस्ते") ||
        text.contains("नमस्कार")
}

private data class SparkleSpec(val dx: Float, val dy: Float, val color: Color)

private val SparkleSpecs = listOf(
    SparkleSpec(-24f, -22f, Color(0xFF18B8F2)),
    SparkleSpec(24f, -24f, Color(0xFFFFD166)),
    SparkleSpec(28f, 4f, Color(0xFF52EEFF)),
    SparkleSpec(-28f, 6f, Color(0xFF3AA4ED)),
    SparkleSpec(0f, -32f, Color(0xFFFFFFFF))
)

/**
 * Tactile spring scale press feedback for cards & pill buttons.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Crisp royal-blue circular civic emblem matching the Jamabandi header reference.
 */
@Composable
fun HaryanaBlueEmblem(
    modifier: Modifier = Modifier,
    celebrate: Boolean = false,
    tint: Color = SoftBlueTokens.EmblemBlue,
    innerFill: Color = Color(0xFFE8F6FE)
) {
    val spin = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val sparkleProgress = remember { Animatable(0f) }

    LaunchedEffect(celebrate) {
        if (celebrate) {
            spin.snapTo(0f)
            scale.snapTo(1f)
            sparkleProgress.snapTo(0f)
            launch {
                spin.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
                )
            }
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 680
                        1f at 0
                        1.18f at 220
                        0.96f at 460
                        1f at 680
                    }
                )
            }
            launch {
                sparkleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = spin.value
                    scaleX = scale.value
                    scaleY = scale.value
                }
        ) {
            val sx = size.width / 64f
            val sy = size.height / 64f
            val s = minOf(sx, sy)

            // Crown finial
            val crown = Path().apply {
                moveTo(32f * s, 4.5f * s)
                cubicTo(33.4f * s, 4.5f * s, 34.4f * s, 5.5f * s, 34.4f * s, 6.8f * s)
                cubicTo(34.4f * s, 7.7f * s, 33.9f * s, 8.5f * s, 33.1f * s, 8.8f * s)
                lineTo(34.5f * s, 11f * s)
                lineTo(29.5f * s, 11f * s)
                lineTo(30.9f * s, 8.8f * s)
                cubicTo(30.1f * s, 8.5f * s, 29.6f * s, 7.7f * s, 29.6f * s, 6.8f * s)
                cubicTo(29.6f * s, 5.5f * s, 30.6f * s, 4.5f * s, 32f * s, 4.5f * s)
                close()
            }
            drawPath(crown, color = tint)

            // Outer wreath arc
            val outerArc = Path().apply {
                moveTo(22.5f * s, 14f * s)
                cubicTo(14.8f * s, 18.2f * s, 10f * s, 26.2f * s, 10f * s, 35f * s)
                cubicTo(10f * s, 47.4f * s, 19.6f * s, 57.5f * s, 32f * s, 57.5f * s)
                cubicTo(44.4f * s, 57.5f * s, 54f * s, 47.4f * s, 54f * s, 35f * s)
                cubicTo(54f * s, 26.2f * s, 49.2f * s, 18.2f * s, 41.5f * s, 14f * s)
            }
            drawPath(outerArc, color = tint, style = Stroke(width = 2.4f * s, cap = StrokeCap.Round))

            // Inner ring arc
            val innerArc = Path().apply {
                moveTo(24f * s, 18.5f * s)
                cubicTo(18.1f * s, 21.8f * s, 14.5f * s, 28f * s, 14.5f * s, 35f * s)
                cubicTo(14.5f * s, 44.7f * s, 22.3f * s, 52.5f * s, 32f * s, 52.5f * s)
                cubicTo(41.7f * s, 52.5f * s, 49.5f * s, 44.7f * s, 49.5f * s, 35f * s)
                cubicTo(49.5f * s, 28f * s, 45.9f * s, 21.8f * s, 40f * s, 18.5f * s)
            }
            drawPath(innerArc, color = tint.copy(alpha = 0.78f), style = Stroke(width = 1.6f * s, cap = StrokeCap.Round))

            // Wreath leaf dots
            listOf(195, 218, 240, 265, 290, 315, 340).forEach { deg ->
                val rad = deg * PI / 180.0
                val cx = (32.0 + cos(rad) * 23.0).toFloat() * s
                val cy = (35.0 + sin(rad) * 23.0).toFloat() * s
                drawCircle(color = tint, radius = 1.9f * s, center = Offset(cx, cy))
            }

            // Inner rising arch
            val arch = Path().apply {
                moveTo(21f * s, 35f * s)
                cubicTo(21f * s, 28.9f * s, 25.9f * s, 24f * s, 32f * s, 24f * s)
                cubicTo(38.1f * s, 24f * s, 43f * s, 28.9f * s, 43f * s, 35f * s)
            }
            drawPath(arch, color = tint, style = Stroke(width = 2.0f * s, cap = StrokeCap.Round))

            // Sun / emblem eye inside arch
            drawCircle(color = innerFill, radius = 3.4f * s, center = Offset(32f * s, 30f * s))
            drawCircle(color = tint, radius = 3.4f * s, center = Offset(32f * s, 30f * s), style = Stroke(width = 1.8f * s))

            // Base shield / water basin
            val shield = Path().apply {
                moveTo(19f * s, 37f * s)
                lineTo(45f * s, 37f * s)
                cubicTo(44.1f * s, 43.2f * s, 38.6f * s, 47.5f * s, 32f * s, 47.5f * s)
                cubicTo(25.4f * s, 47.5f * s, 19.9f * s, 43.2f * s, 19f * s, 37f * s)
                close()
            }
            drawPath(shield, color = innerFill)
            drawPath(shield, color = tint, style = Stroke(width = 1.9f * s, join = StrokeJoin.Round))

            // Water waves
            val wave1 = Path().apply {
                moveTo(23.5f * s, 40.5f * s)
                cubicTo(25.5f * s, 39.3f * s, 27.5f * s, 39.3f * s, 29.5f * s, 40.5f * s)
                cubicTo(31.5f * s, 41.7f * s, 32.5f * s, 41.7f * s, 34.5f * s, 40.5f * s)
                cubicTo(36.5f * s, 39.3f * s, 38.5f * s, 39.3f * s, 40.5f * s, 40.5f * s)
            }
            drawPath(wave1, color = tint, style = Stroke(width = 1.5f * s, cap = StrokeCap.Round))

            val wave2 = Path().apply {
                moveTo(25.5f * s, 44f * s)
                cubicTo(27f * s, 43f * s, 28.5f * s, 43f * s, 30f * s, 44f * s)
                cubicTo(31.5f * s, 45f * s, 32.5f * s, 45f * s, 34f * s, 44f * s)
                cubicTo(35.5f * s, 43f * s, 37f * s, 43f * s, 38.5f * s, 44f * s)
            }
            drawPath(wave2, color = tint, style = Stroke(width = 1.4f * s, cap = StrokeCap.Round))

            // Top trapezoid crest
            val topBlock = Path().apply {
                moveTo(26f * s, 14.5f * s)
                lineTo(38f * s, 14.5f * s)
                lineTo(36f * s, 18.5f * s)
                lineTo(28f * s, 18.5f * s)
                close()
            }
            drawPath(topBlock, color = tint)

            // Bottom ribbon curve
            val ribbon = Path().apply {
                moveTo(20.5f * s, 55.5f * s)
                cubicTo(24.5f * s, 58.6f * s, 28.2f * s, 59.8f * s, 32f * s, 59.8f * s)
                cubicTo(35.8f * s, 59.8f * s, 39.5f * s, 58.6f * s, 43.5f * s, 55.5f * s)
            }
            drawPath(ribbon, color = tint, style = Stroke(width = 2.1f * s, cap = StrokeCap.Round))
            drawCircle(color = innerFill, radius = 1.4f * s, center = Offset(32f * s, 12f * s))
        }

        if (celebrate && sparkleProgress.value > 0f && sparkleProgress.value < 1f) {
            SparkleBurstOverlay(progress = sparkleProgress.value)
        }
    }
}

/**
 * Glossy blue-and-white friendly AI robot avatar matching both reference screenshots.
 */
@Composable
fun AiRobotAvatar(
    modifier: Modifier = Modifier,
    celebrate: Boolean = false
) {
    val wiggle = remember { Animatable(0f) }
    val bounce = remember { Animatable(1f) }
    val sparkleProgress = remember { Animatable(0f) }

    LaunchedEffect(celebrate) {
        if (celebrate) {
            wiggle.snapTo(0f)
            bounce.snapTo(1f)
            sparkleProgress.snapTo(0f)
            launch {
                wiggle.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 720
                        0f at 0
                        -12f at 120
                        10f at 250
                        -7f at 390
                        5f at 540
                        0f at 720
                    }
                )
            }
            launch {
                bounce.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = 720
                        1f at 0
                        1.14f at 180
                        0.96f at 400
                        1.05f at 560
                        1f at 720
                    }
                )
            }
            launch {
                sparkleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = wiggle.value
                    scaleX = bounce.value
                    scaleY = bounce.value
                }
        ) {
            val s = minOf(size.width, size.height) / 112f

            // Outer translucent glow ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE6F8FF), Color(0xFFB8E7FC), Color(0xFF9CD8F7)),
                    center = Offset(56f * s, 45f * s),
                    radius = 58f * s
                ),
                radius = 53f * s,
                center = Offset(56f * s, 56f * s),
                alpha = 0.72f
            )
            // Inner glossy backdrop circle
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFD7F1FE), Color(0xFFA6DEF9)),
                    center = Offset(56f * s, 39f * s),
                    radius = 56f * s
                ),
                radius = 47.5f * s,
                center = Offset(56f * s, 56f * s)
            )
            drawCircle(
                color = Color.White,
                radius = 47.5f * s,
                center = Offset(56f * s, 56f * s),
                style = Stroke(width = 2.4f * s)
            )

            val clipCircle = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = 10f * s,
                        top = 10f * s,
                        right = 102f * s,
                        bottom = 102f * s
                    )
                )
            }

            clipPath(clipCircle) {
                // Inner shoulder glow
                drawOval(
                    color = Color(0xFF7AC8F3).copy(alpha = 0.35f),
                    topLeft = Offset(22f * s, 78f * s),
                    size = Size(68f * s, 36f * s)
                )

                // Torso & shoulders
                val torso = Path().apply {
                    moveTo(27f * s, 104f * s)
                    cubicTo(27f * s, 86.5f * s, 39f * s, 75f * s, 56f * s, 75f * s)
                    cubicTo(73f * s, 75f * s, 85f * s, 86.5f * s, 85f * s, 104f * s)
                    close()
                }
                drawPath(
                    torso,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, Color(0xFFE5F4FD), Color(0xFFB8DDF6)),
                        start = Offset(34f * s, 74f * s),
                        end = Offset(78f * s, 104f * s)
                    )
                )
                drawPath(torso, color = Color(0xFF9CCBF0), style = Stroke(width = 1.5f * s))

                // Chest plate indicator
                drawRoundRect(
                    color = Color(0xFF0B5CA8),
                    topLeft = Offset(46f * s, 83f * s),
                    size = Size(20f * s, 15f * s),
                    cornerRadius = CornerRadius(6f * s, 6f * s)
                )
                drawRoundRect(
                    color = Color(0xFF18B8F2).copy(alpha = 0.9f),
                    topLeft = Offset(49f * s, 86f * s),
                    size = Size(14f * s, 9f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s)
                )
                drawCircle(color = Color.White, radius = 2.2f * s, center = Offset(56f * s, 90.5f * s))

                // Neck
                drawRoundRect(
                    color = Color(0xFFA9D2EE),
                    topLeft = Offset(47f * s, 69f * s),
                    size = Size(18f * s, 9f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s)
                )

                // Left & right ear headphones
                drawRoundRect(
                    color = Color(0xFFEAF6FF),
                    topLeft = Offset(19f * s, 42f * s),
                    size = Size(11f * s, 22f * s),
                    cornerRadius = CornerRadius(5.5f * s, 5.5f * s)
                )
                drawRoundRect(
                    color = Color(0xFF8CC2EA),
                    topLeft = Offset(19f * s, 42f * s),
                    size = Size(11f * s, 22f * s),
                    cornerRadius = CornerRadius(5.5f * s, 5.5f * s),
                    style = Stroke(width = 1.5f * s)
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFF2A9BF0), Color(0xFF0760C2))),
                    topLeft = Offset(21f * s, 46f * s),
                    size = Size(5f * s, 14f * s),
                    cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                )

                drawRoundRect(
                    color = Color(0xFFEAF6FF),
                    topLeft = Offset(82f * s, 42f * s),
                    size = Size(11f * s, 22f * s),
                    cornerRadius = CornerRadius(5.5f * s, 5.5f * s)
                )
                drawRoundRect(
                    color = Color(0xFF8CC2EA),
                    topLeft = Offset(82f * s, 42f * s),
                    size = Size(11f * s, 22f * s),
                    cornerRadius = CornerRadius(5.5f * s, 5.5f * s),
                    style = Stroke(width = 1.5f * s)
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFF2A9BF0), Color(0xFF0760C2))),
                    topLeft = Offset(86f * s, 46f * s),
                    size = Size(5f * s, 14f * s),
                    cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                )

                // Top headset arc
                val headset = Path().apply {
                    moveTo(27f * s, 42f * s)
                    cubicTo(29f * s, 22f * s, 41f * s, 16f * s, 56f * s, 16f * s)
                    cubicTo(71f * s, 16f * s, 83f * s, 22f * s, 85f * s, 42f * s)
                }
                drawPath(headset, color = Color(0xFF8CC7F0), style = Stroke(width = 3.8f * s, cap = StrokeCap.Round))

                // Robot head
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, Color(0xFFEEF8FF), Color(0xFFCCE8FB)),
                        start = Offset(28f * s, 22f * s),
                        end = Offset(84f * s, 74f * s)
                    ),
                    topLeft = Offset(26f * s, 23f * s),
                    size = Size(60f * s, 50f * s),
                    cornerRadius = CornerRadius(23f * s, 23f * s)
                )
                drawRoundRect(
                    color = Color(0xFF9CCBF0),
                    topLeft = Offset(26f * s, 23f * s),
                    size = Size(60f * s, 50f * s),
                    cornerRadius = CornerRadius(23f * s, 23f * s),
                    style = Stroke(width = 1.6f * s)
                )

                // Forehead gloss
                drawOval(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(34f * s, 25f * s),
                    size = Size(28f * s, 9f * s)
                )

                // Dark navy visor
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF0D55A8), Color(0xFF043A82), Color(0xFF022A63)),
                        start = Offset(30f * s, 36f * s),
                        end = Offset(82f * s, 66f * s)
                    ),
                    topLeft = Offset(32f * s, 36f * s),
                    size = Size(48f * s, 29f * s),
                    cornerRadius = CornerRadius(13.5f * s, 13.5f * s)
                )
                drawRoundRect(
                    color = Color(0xFF5EB8F5),
                    topLeft = Offset(32f * s, 36f * s),
                    size = Size(48f * s, 29f * s),
                    cornerRadius = CornerRadius(13.5f * s, 13.5f * s),
                    style = Stroke(width = 1.5f * s)
                )

                // Visor highlight
                val reflection = Path().apply {
                    moveTo(38f * s, 43f * s)
                    cubicTo(42f * s, 39f * s, 51f * s, 38f * s, 61f * s, 39f * s)
                }
                drawPath(reflection, color = Color(0xFF6ED3FF).copy(alpha = 0.45f), style = Stroke(width = 2f * s, cap = StrokeCap.Round))

                // Soft glow behind eyes
                drawRoundRect(
                    color = SoftBlueTokens.CyanGlow.copy(alpha = 0.34f),
                    topLeft = Offset(38.5f * s, 42.5f * s),
                    size = Size(16f * s, 13.5f * s),
                    cornerRadius = CornerRadius(6.5f * s, 6.5f * s)
                )
                drawRoundRect(
                    color = SoftBlueTokens.CyanGlow.copy(alpha = 0.34f),
                    topLeft = Offset(57.5f * s, 42.5f * s),
                    size = Size(16f * s, 13.5f * s),
                    cornerRadius = CornerRadius(6.5f * s, 6.5f * s)
                )

                // Glowing cyan eyes
                drawRoundRect(
                    color = SoftBlueTokens.CyanGlow,
                    topLeft = Offset(41f * s, 45f * s),
                    size = Size(11f * s, 8.5f * s),
                    cornerRadius = CornerRadius(4.25f * s, 4.25f * s)
                )
                drawRoundRect(
                    color = SoftBlueTokens.CyanGlow,
                    topLeft = Offset(60f * s, 45f * s),
                    size = Size(11f * s, 8.5f * s),
                    cornerRadius = CornerRadius(4.25f * s, 4.25f * s)
                )
                drawCircle(color = Color.White.copy(alpha = 0.92f), radius = 1.7f * s, center = Offset(44.2f * s, 47.5f * s))
                drawCircle(color = Color.White.copy(alpha = 0.92f), radius = 1.7f * s, center = Offset(63.2f * s, 47.5f * s))

                // Friendly smile arc
                val smile = Path().apply {
                    moveTo(52f * s, 58.2f * s)
                    cubicTo(53.6f * s, 59.8f * s, 58.4f * s, 59.8f * s, 60f * s, 58.2f * s)
                }
                drawPath(smile, color = SoftBlueTokens.CyanGlow.copy(alpha = 0.78f), style = Stroke(width = 1.8f * s, cap = StrokeCap.Round))
            }
        }

        if (celebrate && sparkleProgress.value > 0f && sparkleProgress.value < 1f) {
            SparkleBurstOverlay(progress = sparkleProgress.value)
        }
    }
}

@Composable
private fun SparkleBurstOverlay(progress: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val alpha = (1f - progress).coerceIn(0f, 1f)
        val scale = (0.6f + progress * 0.8f)
        SparkleSpecs.forEach { sp ->
            val x = cx + sp.dx.dp.toPx() * progress
            val y = cy + sp.dy.dp.toPx() * progress
            drawCircle(
                color = sp.color.copy(alpha = alpha),
                radius = 4.dp.toPx() * scale,
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Very subtle pale swooping curve across the lower ice-blue background area.
 */
@Composable
fun SoftBlueBackgroundCurve(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val rightY = h * 0.34f
        val leftY = h * 0.62f

        val upperSwoop = Path().apply {
            moveTo(0f, leftY)
            cubicTo(w * 0.28f, h * 0.56f, w * 0.64f, h * 0.42f, w, rightY)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = upperSwoop,
            brush = Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(Color(0xFF12365E).copy(alpha = 0.28f), Color.Transparent)
                } else {
                    listOf(Color.White.copy(alpha = 0.44f), Color(0xFFD5EEFD).copy(alpha = 0.14f))
                },
                startY = rightY,
                endY = h
            )
        )

        val arcRibbon = Path().apply {
            moveTo(-12f, h * 0.65f)
            cubicTo(w * 0.32f, h * 0.72f, w * 0.70f, h * 0.78f, w + 12f, h * 0.85f)
        }
        drawPath(
            path = arcRibbon,
            color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.68f),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Status pill ("● Online" / "● Ready" / "● Setup AI") with tap-triggered sonar ripple ring.
 */
@Composable
fun OnlineStatusPill(
    label: String,
    isOnline: Boolean,
    sonarBurstId: Int,
    onClick: () -> Unit,
    isDark: Boolean = false,
    isChecking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isOnline -> if (isDark) Color(0xFF0E3B2F) else SoftBlueTokens.OnlineBg
        isChecking -> if (isDark) Color(0xFF173359) else SoftBlueTokens.CheckingBg
        else -> if (isDark) Color(0xFF3B181E) else SoftBlueTokens.OfflineBg
    }
    val borderColor = when {
        isOnline -> if (isDark) Color(0xFF1F6E54) else SoftBlueTokens.OnlineBorder
        isChecking -> if (isDark) Color(0xFF2C4E78) else SoftBlueTokens.CheckingBorder
        else -> if (isDark) Color(0xFF5D2930) else SoftBlueTokens.OfflineBorder
    }
    val ink = when {
        isOnline -> if (isDark) Color(0xFF6EF0B2) else SoftBlueTokens.OnlineInk
        isChecking -> if (isDark) Color(0xFFCBE6FF) else SoftBlueTokens.CheckingInk
        else -> if (isDark) Color(0xFFF9B7BE) else SoftBlueTokens.OfflineInk
    }
    val dotColor = when {
        isOnline -> SoftBlueTokens.OnlineDot
        isChecking -> SoftBlueTokens.CheckingDot
        else -> SoftBlueTokens.OfflineDot
    }

    val sonar = remember { Animatable(1f) }
    LaunchedEffect(sonarBurstId) {
        if (sonarBurstId > 0) {
            sonar.snapTo(0f)
            sonar.animateTo(1f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
        }
    }

    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier.size(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (sonarBurstId > 0 && sonar.value < 1f) {
                    Canvas(modifier = Modifier.size(10.dp)) {
                        drawCircle(
                            color = dotColor.copy(alpha = (1f - sonar.value) * 0.72f),
                            radius = (size.minDimension / 2f) * (1f + sonar.value * 2.1f)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Sequential 3-dot wave bounce typing indicator inside a crisp white rounded bubble.
 */
@Composable
fun TypingDotsBubble(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "typing_dots")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "typing_phase"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AiRobotAvatar(modifier = Modifier.size(38.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (isDark) SoftBlueTokens.DarkAssistantBubbleBg else SoftBlueTokens.AssistantBubbleBg
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { idx ->
                    val local = ((phase - idx * 0.16f) + 1f) % 1f
                    val wave = sin(local * PI).toFloat().coerceAtLeast(0f)
                    val offsetY = (-4.5f * wave).dp
                    val dotAlpha = 0.50f + 0.50f * wave
                    Box(
                        modifier = Modifier
                            .offset(y = offsetY)
                            .size(7.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(
                                if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.UserPillStart
                            )
                    )
                }
            }
        }
    }
}

/**
 * Compact 4-color Google "G" mark rendered natively with Compose Canvas for the model pill.
 */
@Composable
fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.21f
        val inset = stroke / 2f
        val arcTopLeft = Offset(inset, inset)
        val arcSize = Size(size.width - stroke, size.height - stroke)

        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -38f,
            sweepAngle = 84f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 44f,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 224f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        val barTop = size.height / 2f - stroke / 2f
        drawRect(
            color = Color(0xFF4285F4),
            topLeft = Offset(size.width / 2f, barTop),
            size = Size(size.width / 2f - inset * 0.15f, stroke)
        )
    }
}

/**
 * Diagonal cyan-white shimmer ribbon triggered when typing "namaste" or "नमस्ते".
 */
@Composable
fun NamasteShimmerSweep(
    burstId: Int,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(-0.5f) }
    LaunchedEffect(burstId) {
        if (burstId > 0) {
            progress.snapTo(-0.5f)
            progress.animateTo(
                targetValue = 1.5f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
    }
    if (burstId > 0 && progress.value > -0.49f && progress.value < 1.49f) {
        Canvas(modifier = modifier) {
            val x = size.width * progress.value
            val bandW = size.width * 0.36f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        SoftBlueTokens.CyanGlow.copy(alpha = 0.36f),
                        Color.White.copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    start = Offset(x - bandW / 2f, 0f),
                    end = Offset(x + bandW / 2f, size.height)
                )
            )
        }
    }
}

/**
 * Floating pill toast used for Easter eggs ("Namaste!", "v2.1.5").
 */
@Composable
fun FloatingPillToast(
    message: String?,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDark) Color(0xF20D2140) else Color(0xF5FFFFFF),
            border = BorderStroke(
                1.dp,
                if (isDark) Color(0xFF2B5889) else Color(0xFF8AD1F6)
            ),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = message.orEmpty(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color.White else SoftBlueTokens.Navy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Expanding translucent sky-blue ripple ring for the Home background double-tap Easter egg.
 */
@Composable
fun SkyRippleRing(
    center: Offset,
    burstId: Int,
    radiusDp: Dp = 68.dp,
    modifier: Modifier = Modifier
) {
    val progress = remember(burstId) { Animatable(0f) }
    LaunchedEffect(burstId) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
    }
    if (progress.value < 1f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val baseR = radiusDp.toPx()
            val alpha = (1f - progress.value).coerceIn(0f, 1f)
            drawCircle(
                color = SoftBlueTokens.CyanGlow.copy(alpha = 0.16f * alpha),
                radius = baseR * (0.35f + progress.value * 1.4f),
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.72f * alpha),
                radius = baseR * (0.35f + progress.value * 1.4f),
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}
