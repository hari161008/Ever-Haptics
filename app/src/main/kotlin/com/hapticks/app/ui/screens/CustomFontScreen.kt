package com.hapticks.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import com.hapticks.app.feature.AppFeatures
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hapticks.app.data.HapticsSettings
import com.hapticks.app.ui.theme.AppFontConstants
import com.hapticks.app.ui.theme.AppFontHelper
import com.hapticks.app.ui.theme.AppFontItem
import com.hapticks.app.ui.theme.BuiltInAppFonts
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private fun Modifier.fontCornerRoundingEffect(roundness: Float): Modifier = this.then(
    if (roundness > 0.01f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val blurRadius = roundness * 2.5f
        val alphaMultiplier = 1.0f + roundness * 8.0f
        val alphaBias = -roundness * 3.5f
        val colorMatrix = android.graphics.ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, alphaMultiplier, alphaBias * 255f,
            ),
        )
        Modifier.graphicsLayer {
            val blurEffect = android.graphics.RenderEffect.createBlurEffect(
                blurRadius,
                blurRadius,
                android.graphics.Shader.TileMode.CLAMP,
            )
            val colorFilterEffect = android.graphics.RenderEffect.createColorFilterEffect(
                android.graphics.ColorMatrixColorFilter(colorMatrix),
            )
            val chainEffect = android.graphics.RenderEffect.createChainEffect(
                colorFilterEffect,
                blurEffect,
            )
            renderEffect = chainEffect.asComposeRenderEffect()
        }
    } else {
        Modifier
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomFontScreen(
    settings: HapticsSettings,
    onCustomFontPathChange: (String?) -> Unit,
    onDisplayScaleChange: (Float) -> Unit,
    onFontSizeScaleChange: (Float) -> Unit,
    onFontHeightScaleChange: (Float) -> Unit,
    onFontWidthScaleChange: (Float) -> Unit,
    onFontWeightOverrideChange: (Float) -> Unit,
    onFontOrientationChange: (Float) -> Unit,
    onFontRoundnessChange: (Float) -> Unit,
    onOpenUnlockFeatures: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isProUnlocked by remember { AppFeatures.observeProUnlocked(context) }.collectAsState()

    val savedFontValue = settings.customFontPath ?: AppFontConstants.FONT_ID_SYSTEM
    var selectedFontId by remember(savedFontValue) {
        mutableStateOf(if (savedFontValue.isEmpty()) AppFontConstants.FONT_ID_SYSTEM else savedFontValue)
    }

    var displayScale by remember(settings.displayScale) { mutableFloatStateOf(settings.displayScale) }
    var fontSizeScale by remember(settings.fontSizeScale) { mutableFloatStateOf(settings.fontSizeScale) }
    var fontHeightScale by remember(settings.fontHeightScale) { mutableFloatStateOf(settings.fontHeightScale) }
    var fontWidthScale by remember(settings.fontWidthScale) { mutableFloatStateOf(settings.fontWidthScale) }
    var fontWeightOverride by remember(settings.fontWeightOverride) { mutableFloatStateOf(settings.fontWeightOverride) }
    var fontOrientation by remember(settings.fontOrientation) { mutableFloatStateOf(settings.fontOrientation) }
    var fontRoundness by remember(settings.fontRoundness) { mutableFloatStateOf(settings.fontRoundness) }

    var isFontAdjustmentsExpanded by remember { mutableStateOf(false) }
    var isDisplaySizeExpanded by remember { mutableStateOf(false) }
    var customFileVersion by remember { mutableIntStateOf(0) }

    val activeTransform = remember(fontHeightScale, fontWidthScale, fontOrientation) {
        val effectiveScaleX = if (fontHeightScale > 0.01f) fontWidthScale / fontHeightScale else fontWidthScale
        if (effectiveScaleX != 1.0f || fontOrientation != 0f) {
            TextGeometricTransform(
                scaleX = effectiveScaleX,
                skewX = -fontOrientation / 60f,
            )
        } else {
            null
        }
    }

    val weightOffset = remember(fontWeightOverride) { (fontWeightOverride - 400f).roundToInt() }
    val previewHeadingWeight = remember(weightOffset) { FontWeight((FontWeight.Bold.weight + weightOffset).coerceIn(100, 900)) }
    val previewBodyWeight = remember(weightOffset) { FontWeight((FontWeight.Normal.weight + weightOffset).coerceIn(100, 900)) }
    val previewPrimaryWeight = remember(weightOffset) { FontWeight((FontWeight.SemiBold.weight + weightOffset).coerceIn(100, 900)) }

    val activePreviewFamily: FontFamily = remember(selectedFontId, customFileVersion) {
        AppFontHelper.resolveFontFamily(selectedFontId)
    }

    var inspectingFontItem by remember { mutableStateOf<AppFontItem?>(null) }

    val fontPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val fontFile = File(context.filesDir, "custom_font.ttf")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        fontFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    onCustomFontPathChange(fontFile.absolutePath)
                    selectedFontId = fontFile.absolutePath
                    customFileVersion++
                    Toast.makeText(context, "Custom font loaded", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Failed to load font file: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val customFile = remember(selectedFontId, customFileVersion) {
        val file = File(context.filesDir, "custom_font.ttf")
        if (file.exists()) file else null
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Fonts", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            // ── Pinned Live Preview Container (locked from scrolling) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.FontDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = AppFontHelper.getFontDisplayName(selectedFontId),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Live Preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Text(
                        text = "The quick brown fox jumps over the lazy dog.",
                        fontFamily = activePreviewFamily,
                        fontSize = (19 * fontSizeScale * fontHeightScale).sp,
                        fontWeight = previewHeadingWeight,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = (26 * fontSizeScale * fontHeightScale).sp,
                        style = LocalTextStyle.current.copy(textGeometricTransform = activeTransform),
                        modifier = Modifier.fontCornerRoundingEffect(fontRoundness),
                    )

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Sphinx of black quartz, judge my vow. Ever Haptics pairs Material You expressive typography with dynamic color theming across all screens.",
                                fontFamily = activePreviewFamily,
                                fontSize = (14 * fontSizeScale * fontHeightScale).sp,
                                fontWeight = previewBodyWeight,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = (21 * fontSizeScale * fontHeightScale).sp,
                                style = LocalTextStyle.current.copy(textGeometricTransform = activeTransform),
                                modifier = Modifier.fontCornerRoundingEffect(fontRoundness),
                            )
                            Text(
                                text = "100% Tactile • 0123456789",
                                fontFamily = activePreviewFamily,
                                fontSize = (15 * fontSizeScale * fontHeightScale).sp,
                                fontWeight = previewPrimaryWeight,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 0.5.sp,
                                lineHeight = (22 * fontSizeScale * fontHeightScale).sp,
                                style = LocalTextStyle.current.copy(textGeometricTransform = activeTransform),
                                modifier = Modifier.fontCornerRoundingEffect(fontRoundness),
                            )
                        }
                    }
                }
            }
            }

            // ── Scrollable Font Controls & Font List ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp + navBarBottom),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // ── Font Adjustments ──
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isFontAdjustmentsExpanded = !isFontAdjustmentsExpanded },
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Font Adjustments",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (!isFontAdjustmentsExpanded) {
                                    Text(
                                        "Height ${(fontHeightScale * 100).roundToInt()}%, Width ${(fontWidthScale * 100).roundToInt()}%, Weight ${fontWeightOverride.roundToInt()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilledTonalIconButton(
                                    onClick = {
                                        fontHeightScale = 1.0f
                                        fontWidthScale = 1.0f
                                        fontWeightOverride = 400f
                                        fontOrientation = 0f
                                        fontRoundness = 0.0f
                                        onFontHeightScaleChange(1.0f)
                                        onFontWidthScaleChange(1.0f)
                                        onFontWeightOverrideChange(400f)
                                        onFontOrientationChange(0f)
                                        onFontRoundnessChange(0.0f)
                                    },
                                    modifier = Modifier.size(28.dp),
                                    shape = CircleShape,
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Reset adjustments",
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { isFontAdjustmentsExpanded = !isFontAdjustmentsExpanded },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isFontAdjustmentsExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = if (isFontAdjustmentsExpanded) "Collapse" else "Expand",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isFontAdjustmentsExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                                // Height
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Height", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${(fontHeightScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = fontHeightScale,
                                    onValueChange = { fontHeightScale = it },
                                    onValueChangeFinished = { onFontHeightScaleChange(fontHeightScale) },
                                    valueRange = 0.70f..1.50f,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(Modifier.height(8.dp))

                                // Width
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Width", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${(fontWidthScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = fontWidthScale,
                                    onValueChange = { fontWidthScale = it },
                                    onValueChangeFinished = { onFontWidthScaleChange(fontWidthScale) },
                                    valueRange = 0.70f..1.50f,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(Modifier.height(8.dp))

                                // Weight
                                val weightLabel = when (fontWeightOverride.roundToInt()) {
                                    in 100..150 -> "Thin (100)"
                                    in 151..250 -> "Extra Light (200)"
                                    in 251..350 -> "Light (300)"
                                    in 351..450 -> "Normal (400)"
                                    in 451..550 -> "Medium (500)"
                                    in 551..650 -> "Semi Bold (600)"
                                    in 651..750 -> "Bold (700)"
                                    in 751..850 -> "Extra Bold (800)"
                                    else -> "Black (900)"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Weight", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(weightLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = fontWeightOverride,
                                    onValueChange = { fontWeightOverride = it },
                                    onValueChangeFinished = { onFontWeightOverrideChange(fontWeightOverride) },
                                    valueRange = 100f..900f,
                                    steps = 7,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(Modifier.height(8.dp))

                                // Orientation
                                val orientationDeg = fontOrientation.roundToInt()
                                val orientationLabel = when {
                                    orientationDeg == 0 -> "0° (Upright)"
                                    orientationDeg > 0 -> "+${orientationDeg}° (Italic)"
                                    else -> "${orientationDeg}° (Reverse)"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Orientation", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(orientationLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = fontOrientation,
                                    onValueChange = { fontOrientation = it },
                                    onValueChangeFinished = { onFontOrientationChange(fontOrientation) },
                                    valueRange = -30f..30f,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(Modifier.height(8.dp))

                                // Font Corner Rounding
                                val fontRoundPercent = (fontRoundness * 100).roundToInt()
                                val fontRoundLabel = when {
                                    fontRoundPercent == 0 -> "0% (Sharp)"
                                    fontRoundPercent >= 75 -> "$fontRoundPercent% (Curved)"
                                    else -> "$fontRoundPercent% (Rounded)"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column {
                                        Text("Font Corner Rounding", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                        Text("Round sharp corners in font letters", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(fontRoundLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = fontRoundness,
                                    onValueChange = { fontRoundness = it },
                                    onValueChangeFinished = { onFontRoundnessChange(fontRoundness) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )

                    // ── Display & Font Scaling Sliders ──
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isDisplaySizeExpanded = !isDisplaySizeExpanded },
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Display & Font Size",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (!isDisplaySizeExpanded) {
                                    Text(
                                        "Display ${(displayScale * 100).roundToInt()}%, Font ${(fontSizeScale * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilledTonalIconButton(
                                    onClick = {
                                        displayScale = 1.0f
                                        fontSizeScale = 1.0f
                                        onDisplayScaleChange(1.0f)
                                        onFontSizeScaleChange(1.0f)
                                    },
                                    modifier = Modifier.size(28.dp),
                                    shape = CircleShape,
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Reset scale",
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { isDisplaySizeExpanded = !isDisplaySizeExpanded },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isDisplaySizeExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = if (isDisplaySizeExpanded) "Collapse" else "Expand",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isDisplaySizeExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Display Scaling", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${(displayScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = displayScale,
                                    onValueChange = { displayScale = it },
                                    onValueChangeFinished = { onDisplayScaleChange(displayScale) },
                                    valueRange = 0.70f..1.40f,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Font Size", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${(fontSizeScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = fontSizeScale,
                                    onValueChange = { fontSizeScale = it },
                                    onValueChangeFinished = { onFontSizeScaleChange(fontSizeScale) },
                                    valueRange = 0.70f..1.40f,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            // ── Custom Font File (.ttf) Section ──
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Custom Font File",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 4.dp),
                )

                val isCustomFileActive = customFile != null && selectedFontId == customFile.absolutePath

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isCustomFileActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else Color.Transparent,
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                if (isProUnlocked) fontPickerLauncher.launch("font/ttf")
                                else onOpenUnlockFeatures()
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                if (isProUnlocked) Icons.Rounded.FolderOpen else Icons.Rounded.Lock,
                                contentDescription = if (isProUnlocked) "Pick .ttf file" else "Pro feature",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (!isProUnlocked) {
                                        onOpenUnlockFeatures()
                                    } else if (customFile != null) {
                                        selectedFontId = customFile.absolutePath
                                        onCustomFontPathChange(customFile.absolutePath)
                                    } else {
                                        fontPickerLauncher.launch("font/ttf")
                                    }
                                },
                        ) {
                            Text(
                                text = if (customFile != null) "Imported Font (${customFile.name})" else "Pick external .ttf file",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isCustomFileActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCustomFileActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when {
                                    !isProUnlocked -> "Pro · Tap to unlock external .ttf fonts"
                                    customFile != null -> "Tap to activate or replace"
                                    else -> "Load any TrueType font from device storage"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (customFile != null) {
                            IconButton(
                                onClick = {
                                    customFile.delete()
                                    selectedFontId = AppFontConstants.FONT_ID_SYSTEM
                                    onCustomFontPathChange(null)
                                    customFileVersion++
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete imported font",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }

                            RadioButton(
                                selected = isCustomFileActive,
                                onClick = {
                                    selectedFontId = customFile.absolutePath
                                    onCustomFontPathChange(customFile.absolutePath)
                                },
                            )
                        }
                    }
                }
            }

            // ── Categorized Built-in Fonts Sections ──
            val fontCategories = remember { BuiltInAppFonts.groupBy { it.category }.entries.toList() }
            fontCategories.forEach { (category, fontsInCategory) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 4.dp),
                    )

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(6.dp),
                        ) {
                            fontsInCategory.forEachIndexed { index, fontItem ->
                                val isSelected = (selectedFontId == fontItem.id) ||
                                    (fontItem.id == AppFontConstants.FONT_ID_SYSTEM &&
                                        (selectedFontId.isEmpty() || selectedFontId == "system" || (selectedFontId.startsWith("/") && !File(selectedFontId).exists())))

                                val targetBg = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    Color.Transparent
                                }
                                val animatedBg by animateColorAsState(targetBg, label = "fontItemBg")

                                val selectFont = {
                                    selectedFontId = fontItem.id
                                    val pathToSave = if (fontItem.id == AppFontConstants.FONT_ID_SYSTEM) null else fontItem.id
                                    onCustomFontPathChange(pathToSave)
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(animatedBg)
                                        .clickable(onClick = selectFont)
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = { inspectingFontItem = fontItem },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = "About & License for ${fontItem.name}",
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fontItem.name,
                                            fontFamily = fontItem.fontFamily,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${fontItem.styleTag} • ${fontItem.designer.split(",").firstOrNull() ?: fontItem.designer}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    RadioButton(
                                        selected = isSelected,
                                        onClick = selectFont,
                                    )
                                }

                                if (index < fontsInCategory.size - 1) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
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

    inspectingFontItem?.let { fontItem ->
        FontInfoLicenseDialog(
            fontItem = fontItem,
            onDismiss = { inspectingFontItem = null },
        )
    }
}

@Composable
fun FontInfoLicenseDialog(
    fontItem: AppFontItem,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var showFullLicense by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = fontItem.name,
                        fontFamily = fontItem.fontFamily,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(
                        text = fontItem.styleTag,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column {
                    Text(
                        text = "DESIGNER",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = fontItem.designer,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column {
                    Text(
                        text = "ABOUT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = fontItem.about,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                }

                if (fontItem.upstreamUrl.isNotEmpty() && fontItem.upstreamUrl.startsWith("http")) {
                    FilledTonalButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fontItem.upstreamUrl))
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("View on Google Fonts / Project")
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "LICENSE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = { showFullLicense = !showFullLicense },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = if (showFullLicense) "Hide text" else "Show license text",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }

                    Text(
                        text = fontItem.copyrightNotice,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = fontItem.licenseName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    AnimatedVisibility(visible = showFullLicense) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Font License", fontItem.licenseText))
                                            Toast.makeText(context, "License copied to clipboard", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copy", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Text(
                                    text = fontItem.licenseText,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = onDismiss,
                shape = CircleShape,
            ) {
                Text("Close")
            }
        },
    )
}
