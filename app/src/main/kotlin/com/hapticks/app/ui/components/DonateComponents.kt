package com.hapticks.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.createBitmap
import com.hapticks.app.ui.theme.PetalMaterialShapes
import kotlinx.coroutines.delay
import kotlin.math.sin

object DonateUrls {
    const val EVER_HAPTICS_DONATE_URL = "https://hariprabhu.com/Ever-Haptics/#donate"
    const val DEFAULT_DONATE_URL = "https://hariprabhu.com/#donate"
    const val BUY_ME_A_COFFEE_URL = "https://buymeacoffee.com/hariprabhu"
    const val GITHUB_SPONSORS_URL = "https://github.com/sponsors/hari161008"
}

@Composable
private fun rememberAppIconPainter(): BitmapPainter {
    val context = LocalContext.current
    return remember {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val width = drawable.intrinsicWidth.coerceAtLeast(1)
        val height = drawable.intrinsicHeight.coerceAtLeast(1)
        val bitmap = createBitmap(width, height)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        BitmapPainter(bitmap.asImageBitmap())
    }
}

/**
 * Floating Donate popup shown on the 2nd launch of the app (ported from Ever Dialer).
 */
@Composable
fun LaunchDonateDialog(
    onDonate: () -> Unit,
    onLater: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    var secondsRemaining by remember { mutableIntStateOf(10) }

    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(Unit) {
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining--
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.82f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "donateDialogScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "donateDialogAlpha",
    )

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .scale(scale)
                .alpha(alpha),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Image(
                            painter = rememberAppIconPainter(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Support Ever Haptics",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "Open Source Project",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = "Donate to this open source project using \"UPI, Buy me a coffee or GitHub Sponsor\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                lineHeight = 20.sp,
                            )
                        }
                    }

                    Text(
                        text = "Your contribution helps keep Ever Haptics completely free, privacy-friendly, and actively maintained.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                    )

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onLater,
                            enabled = secondsRemaining == 0,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = if (secondsRemaining > 0) "Later (${secondsRemaining}s)" else "Later",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Button(
                            onClick = onDonate,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Donate", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dialog letting the user choose between opening a donation link in Phone Browser or In-App WebView.
 */
@Composable
fun DonateOptionDialog(
    title: String = "Donate",
    description: String = "Choose how you'd like to open the donation page:",
    icon: ImageVector = Icons.Rounded.Favorite,
    badgeVariant: PetalBadgeVariant = PetalBadgeVariant.PRIMARY,
    onDismiss: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenInApp: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            PetalShapedIcon(
                icon = icon,
                shape = PetalMaterialShapes.Heart,
                variant = badgeVariant,
                size = 52.dp,
                iconSize = 26.dp,
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    PetalGroupRow(
                        icon = Icons.Outlined.OpenInBrowser,
                        title = "Open in Phone Browser",
                        subtitle = "Use Chrome, Firefox or default browser",
                        position = PetalGroupPosition.TOP,
                        badgeShape = PetalMaterialShapes.Cookie9Sided,
                        variant = PetalBadgeVariant.PRIMARY,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        onClick = onOpenBrowser,
                    )
                    PetalGroupRow(
                        icon = Icons.Outlined.PhoneAndroid,
                        title = "Open in App",
                        subtitle = "In-app web view with floating controls",
                        position = PetalGroupPosition.BOTTOM,
                        badgeShape = PetalMaterialShapes.Sunny,
                        variant = PetalBadgeVariant.SECONDARY,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        onClick = onOpenInApp,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

/**
 * Animated Mount Fuji Donate card ported from Ever Dialer's About screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonateContainer(
    modifier: Modifier = Modifier,
    onDonateClick: () -> Unit,
    onBuyMeACoffeeClick: () -> Unit,
    onGitHubSponsorClick: () -> Unit,
    onUpiClick: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "donateLandscapeMotion")
    val cloud1Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "cloud1",
    )
    val cloud2Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(23000, easing = LinearEasing), RepeatMode.Restart),
        label = "cloud2",
    )
    val cloud3Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(19500, easing = LinearEasing), RepeatMode.Restart),
        label = "cloud3",
    )
    val starTwinkle by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "starTwinkle",
    )
    val mistOffset by infiniteTransition.animateFloat(
        initialValue = -30f,
        targetValue = 30f,
        animationSpec = infiniteRepeatable(tween(5200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mistOffset",
    )
    val petalProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(10000, easing = LinearEasing), RepeatMode.Restart),
        label = "petals",
    )

    val primaryCol = MaterialTheme.colorScheme.primary
    val secondaryCol = MaterialTheme.colorScheme.secondary
    val tertiaryCol = MaterialTheme.colorScheme.tertiary
    val surfaceCol = MaterialTheme.colorScheme.surfaceContainerHigh
    val isDark = isSystemInDarkTheme()

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = petalGroupColor(),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 190.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(32.dp)),
            ) {
                val w = size.width
                val h = size.height

                val sunCenter = Offset(w * 0.85f, h * 0.28f)
                val sunRadius = h * 0.145f
                drawCircle(
                    color = (if (isDark) Color(0xFFFF7A70) else Color(0xFFE85D56)).copy(alpha = if (isDark) 0.12f else 0.10f),
                    center = sunCenter,
                    radius = sunRadius * 1.65f,
                )
                drawCircle(
                    color = (if (isDark) Color(0xFFFF7A70) else Color(0xFFE85D56)).copy(alpha = if (isDark) 0.42f else 0.36f),
                    center = sunCenter,
                    radius = sunRadius,
                )

                fun drawSparkleStar(cx: Float, cy: Float, starSize: Float, starAlpha: Float) {
                    val sPath = Path().apply {
                        moveTo(cx, cy - starSize)
                        quadraticTo(cx, cy, cx + starSize, cy)
                        quadraticTo(cx, cy, cx, cy + starSize)
                        quadraticTo(cx, cy, cx - starSize, cy)
                        quadraticTo(cx, cy, cx, cy - starSize)
                        close()
                    }
                    drawPath(sPath, color = Color.White.copy(alpha = starAlpha.coerceIn(0f, 1f)))
                }

                drawSparkleStar(w * 0.64f, h * 0.14f, 5.5f, starTwinkle * 0.65f)
                drawSparkleStar(w * 0.74f, h * 0.10f, 7f, (1.25f - starTwinkle) * 0.75f)
                drawSparkleStar(w * 0.94f, h * 0.15f, 5f, starTwinkle * 0.55f)

                fun drawFlatCloud(x: Float, y: Float, cloudW: Float, cloudH: Float, cloudAlpha: Float) {
                    val cColor = (if (isDark) Color(0xFFE2E8F0) else Color.White).copy(alpha = cloudAlpha)
                    drawRoundRect(
                        color = cColor,
                        topLeft = Offset(x, y),
                        size = Size(cloudW, cloudH),
                        cornerRadius = CornerRadius(cloudH / 2f, cloudH / 2f),
                    )
                    drawRoundRect(
                        color = cColor,
                        topLeft = Offset(x + cloudW * 0.22f, y - cloudH * 0.55f),
                        size = Size(cloudW * 0.52f, cloudH * 0.9f),
                        cornerRadius = CornerRadius(cloudH / 2f, cloudH / 2f),
                    )
                }

                val c1W = 82f
                drawFlatCloud(-c1W + ((cloud1Progress + 0.15f) % 1f) * (w + c1W * 2f), h * 0.15f, c1W, 13f, if (isDark) 0.16f else 0.36f)
                val c2W = 64f
                drawFlatCloud(-c2W + ((cloud2Progress + 0.62f) % 1f) * (w + c2W * 2f), h * 0.38f, c2W, 11f, if (isDark) 0.12f else 0.28f)
                val c3W = 72f
                drawFlatCloud((w + c3W) - ((cloud3Progress + 0.35f) % 1f) * (w + c3W * 2f), h * 0.55f, c3W, 11f, if (isDark) 0.11f else 0.25f)

                val hillPath = Path().apply {
                    moveTo(w * 0.16f, h + 6f)
                    cubicTo(w * 0.36f, h * 0.76f, w * 0.56f, h * 0.72f, w * 0.74f, h * 0.80f)
                    cubicTo(w * 0.88f, h * 0.86f, w * 0.96f, h * 0.74f, w * 1.08f, h * 0.78f)
                    lineTo(w * 1.08f, h + 6f)
                    close()
                }
                drawPath(hillPath, color = tertiaryCol.copy(alpha = if (isDark) 0.18f else 0.13f))

                val fujiLeftBase = w * 0.22f
                val fujiRightBase = w * 1.08f
                val fujiCraterLeft = w * 0.665f
                val fujiCraterRight = w * 0.765f
                val fujiPeakY = h * 0.29f
                val fujiBottomY = h + 8f

                val fujiBodyPath = Path().apply {
                    moveTo(fujiLeftBase, fujiBottomY)
                    cubicTo(w * 0.43f, h * 0.84f, w * 0.57f, h * 0.56f, fujiCraterLeft, fujiPeakY)
                    lineTo(fujiCraterRight, fujiPeakY)
                    cubicTo(w * 0.85f, h * 0.56f, w * 0.96f, h * 0.84f, fujiRightBase, fujiBottomY)
                    close()
                }
                drawPath(
                    fujiBodyPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryCol.copy(alpha = if (isDark) 0.38f else 0.24f),
                            secondaryCol.copy(alpha = if (isDark) 0.48f else 0.30f),
                        ),
                        startY = fujiPeakY,
                        endY = fujiBottomY,
                    ),
                )

                val fujiCenterX = (fujiCraterLeft + fujiCraterRight) * 0.5f
                val fujiShadowPath = Path().apply {
                    moveTo(fujiCenterX + w * 0.01f, fujiPeakY)
                    lineTo(fujiCraterRight, fujiPeakY)
                    cubicTo(w * 0.85f, h * 0.56f, w * 0.96f, h * 0.84f, fujiRightBase, fujiBottomY)
                    lineTo(w * 0.79f, fujiBottomY)
                    cubicTo(w * 0.77f, h * 0.76f, w * 0.75f, h * 0.54f, fujiCenterX + w * 0.01f, fujiPeakY)
                    close()
                }
                drawPath(
                    fujiShadowPath,
                    color = (if (isDark) Color(0xFF101828) else primaryCol).copy(alpha = if (isDark) 0.26f else 0.13f),
                )

                val snowLeftX = w * 0.575f
                val snowRightX = w * 0.855f
                val snowDropY = fujiPeakY + h * 0.22f
                val snowCapPath = Path().apply {
                    moveTo(fujiCraterLeft, fujiPeakY)
                    lineTo(fujiCraterRight, fujiPeakY)
                    cubicTo(w * 0.795f, fujiPeakY + h * 0.09f, w * 0.825f, fujiPeakY + h * 0.16f, snowRightX, snowDropY)
                    quadraticTo(w * 0.805f, snowDropY + h * 0.045f, w * 0.77f, snowDropY - h * 0.015f)
                    quadraticTo(w * 0.715f, snowDropY + h * 0.05f, w * 0.66f, snowDropY - h * 0.015f)
                    quadraticTo(w * 0.615f, snowDropY + h * 0.04f, snowLeftX, snowDropY)
                    cubicTo(w * 0.605f, fujiPeakY + h * 0.16f, w * 0.635f, fujiPeakY + h * 0.09f, fujiCraterLeft, fujiPeakY)
                    close()
                }
                drawPath(snowCapPath, color = Color.White.copy(alpha = if (isDark) 0.80f else 0.92f))

                val snowShadePath = Path().apply {
                    moveTo(fujiCenterX + w * 0.01f, fujiPeakY)
                    lineTo(fujiCraterRight, fujiPeakY)
                    cubicTo(w * 0.795f, fujiPeakY + h * 0.09f, w * 0.825f, fujiPeakY + h * 0.16f, snowRightX, snowDropY)
                    quadraticTo(w * 0.805f, snowDropY + h * 0.045f, w * 0.77f, snowDropY - h * 0.015f)
                    quadraticTo(w * 0.74f, snowDropY + h * 0.02f, fujiCenterX + w * 0.01f, fujiPeakY)
                    close()
                }
                drawPath(
                    snowShadePath,
                    color = (if (isDark) Color(0xFFB8CCE0) else Color(0xFFDCE8F5)).copy(alpha = 0.55f),
                )

                val fgHillPath = Path().apply {
                    moveTo(w * 0.28f, h + 6f)
                    cubicTo(w * 0.50f, h * 0.84f, w * 0.74f, h * 0.86f, w * 1.06f, h * 0.80f)
                    lineTo(w * 1.06f, h + 6f)
                    close()
                }
                drawPath(fgHillPath, color = surfaceCol.copy(alpha = if (isDark) 0.65f else 0.55f))

                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            (if (isDark) Color.White else surfaceCol).copy(alpha = if (isDark) 0.14f else 0.45f),
                            Color.Transparent,
                        ),
                    ),
                    topLeft = Offset(w * 0.52f + mistOffset * 0.6f, h * 0.78f),
                    size = Size(w * 0.48f, 12f),
                    cornerRadius = CornerRadius(6f, 6f),
                )

                val petalColors = listOf(Color(0xFFFF80AB), Color(0xFFFFA6C9), Color(0xFFFFB2DD))
                for (i in 0..4) {
                    val pT = (petalProgress + i * 0.20f) % 1.0f
                    val pX = w * (0.94f - pT * 0.40f) + sin(pT * 6.28f + i) * 14f
                    val pY = h * 0.10f + pT * (h * 0.78f)
                    val pAlpha = (sin(pT * 3.14f) * (if (isDark) 0.65f else 0.75f)).coerceIn(0f, 1f)
                    val pLen = 7.5f + (i % 2) * 2.5f
                    val pWid = 4.2f
                    val petalPath = Path().apply {
                        moveTo(pX, pY - pLen * 0.5f)
                        quadraticTo(pX + pWid, pY, pX, pY + pLen * 0.5f)
                        quadraticTo(pX - pWid, pY, pX, pY - pLen * 0.5f)
                        close()
                    }
                    drawPath(petalPath, color = petalColors[i % petalColors.size].copy(alpha = pAlpha))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "SUPPORT DEVELOPMENT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }

                Text(
                    text = "Donate",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Text(
                    text = "Support this open-source project and future updates. Every contribution matters!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(0.68f),
                )

                Spacer(Modifier.height(4.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = onDonateClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Contribute", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }

                    ShimmerGradientPillButton(
                        text = "Buy Me A Coffee",
                        gradientColors = listOf(Color(0xFFFFDD00), Color(0xFFFFC000), Color(0xFFFFA500)),
                        contentColor = Color(0xFF231600),
                        shimmerDurationMs = 3200,
                        onClick = onBuyMeACoffeeClick,
                        leadingIcon = { SteamingCoffeeCup(modifier = Modifier.size(18.dp), cupColor = Color(0xFF231600)) },
                    )

                    ShimmerGradientPillButton(
                        text = "GitHub Sponsor",
                        gradientColors = listOf(Color(0xFFEA4AAA), Color(0xFFD63384), Color(0xFFBE185D)),
                        contentColor = Color.White,
                        shimmerDurationMs = 3200,
                        onClick = onGitHubSponsorClick,
                        leadingIcon = { Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(16.dp)) },
                    )

                    ShimmerGradientPillButton(
                        text = "UPI",
                        gradientColors = listOf(Color(0xFF00A86B), Color(0xFF00897B), Color(0xFF00695C)),
                        contentColor = Color.White,
                        shimmerDurationMs = 3400,
                        onClick = onUpiClick,
                        leadingIcon = { Icon(Icons.Rounded.CurrencyRupee, null, tint = Color.White, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShimmerGradientPillButton(
    text: String,
    gradientColors: List<Color>,
    contentColor: Color,
    shimmerDurationMs: Int,
    onClick: () -> Unit,
    leadingIcon: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pillScale",
    )
    val infiniteTransition = rememberInfiniteTransition(label = "pillShimmer")
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(durationMillis = shimmerDurationMs, easing = LinearEasing), RepeatMode.Restart),
        label = "pillShimmerPhase",
    )

    Surface(
        onClick = onClick,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
        interactionSource = interactionSource,
    ) {
        Box(
            modifier = Modifier
                .background(Brush.horizontalGradient(gradientColors))
                .drawWithContent {
                    drawContent()
                    if (shimmerPhase in -0.3f..1.3f) {
                        val sweepWidth = size.width * 0.45f
                        val startX = size.width * shimmerPhase - sweepWidth / 2
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.10f), Color.Transparent),
                                start = Offset(startX, 0f),
                                end = Offset(startX + sweepWidth, size.height),
                            ),
                        )
                    }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                leadingIcon()
                Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = contentColor, letterSpacing = 0.2.sp)
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun SteamingCoffeeCup(
    modifier: Modifier = Modifier,
    cupColor: Color = Color(0xFF231600),
) {
    val steamTransition = rememberInfiniteTransition(label = "steamTransition")
    val steamTime by steamTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "steamTime",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cupTop = h * 0.44f
        val cupBottom = h * 0.94f
        val cupLeft = w * 0.10f
        val cupRight = w * 0.72f
        val cupWidth = cupRight - cupLeft

        val cupPath = Path().apply {
            moveTo(cupLeft, cupTop)
            lineTo(cupRight, cupTop)
            cubicTo(cupRight, cupBottom, cupRight - cupWidth * 0.15f, cupBottom, cupLeft + cupWidth * 0.5f, cupBottom)
            cubicTo(cupLeft + cupWidth * 0.15f, cupBottom, cupLeft, cupBottom, cupLeft, cupTop)
            close()
        }
        drawPath(cupPath, color = cupColor)

        val handleCenterY = cupTop + (cupBottom - cupTop) * 0.42f
        val handleRadius = (cupBottom - cupTop) * 0.32f
        drawArc(
            color = cupColor,
            startAngle = -75f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cupRight - handleRadius * 0.4f, handleCenterY - handleRadius),
            size = Size(handleRadius * 1.35f, handleRadius * 2f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )

        drawLine(
            color = cupColor,
            start = Offset(cupLeft - w * 0.05f, cupBottom + 1.dp.toPx()),
            end = Offset(cupRight + w * 0.08f, cupBottom + 1.dp.toPx()),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )

        for ((xRatio, phaseOffset) in listOf(0.30f to 0.0f, 0.52f to 0.5f)) {
            val progress = (steamTime + phaseOffset) % 1.0f
            val currentY = cupTop - progress * (cupTop * 0.95f)
            val sway = sin(progress * 6.28318f) * (w * 0.09f)
            val currentX = w * xRatio + sway
            val alpha = sin(progress * 3.14159f).coerceIn(0f, 1f) * 0.85f
            val segmentLen = cupTop * 0.35f
            val steamPath = Path().apply {
                moveTo(currentX, currentY + segmentLen * 0.5f)
                cubicTo(currentX - sway * 0.6f, currentY + segmentLen * 0.2f, currentX + sway * 0.6f, currentY - segmentLen * 0.2f, currentX, currentY - segmentLen * 0.5f)
            }
            drawPath(
                path = steamPath,
                color = cupColor.copy(alpha = alpha),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}
