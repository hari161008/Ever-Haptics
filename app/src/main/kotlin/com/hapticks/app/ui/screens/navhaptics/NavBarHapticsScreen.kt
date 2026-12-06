package com.hapticks.app.ui.screens.navhaptics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WidthNormal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hapticks.app.R
import com.hapticks.app.data.EdgeBackSide
import com.hapticks.app.data.HapticsSettings
import com.hapticks.app.haptics.HapticPattern
import com.hapticks.app.ui.components.FeatureColors
import com.hapticks.app.ui.components.PetalBadgeVariant
import com.hapticks.app.ui.components.PetalButtonGroupItem
import com.hapticks.app.ui.components.PetalChoiceButtonGroup
import com.hapticks.app.ui.components.PetalFeatureHero
import com.hapticks.app.ui.components.PetalFeatureScreen
import com.hapticks.app.ui.components.PetalGroupControlRow
import com.hapticks.app.ui.components.PetalGroupPosition
import com.hapticks.app.ui.components.PetalGroupToggleRow
import com.hapticks.app.ui.components.PetalResetFooter
import com.hapticks.app.ui.components.PetalSection
import com.hapticks.app.ui.components.PetalSliderRow
import com.hapticks.app.ui.components.entrance
import com.hapticks.app.ui.components.hapticTuningRows
import com.hapticks.app.ui.haptics.performHapticSliderTick
import com.hapticks.app.ui.theme.PetalIcons
import com.hapticks.app.ui.theme.PetalMaterialShapes
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val EDGE_PREVIEW_DURATION_MS = 2000L

@Composable
fun NavBarHapticsScreen(
    settings: HapticsSettings,
    onNavBarHapticEnabledChange: (Boolean) -> Unit,
    onPatternSelected: (HapticPattern) -> Unit,
    onIntensityCommit: (Float) -> Unit,
    onTestHaptic: () -> Unit,
    onResetToDefaults: () -> Unit,
    onOpenCustomEditor: () -> Unit,
    onClearCustomSequence: () -> Unit = {},
    onEdgeBackEnabledChange: (Boolean) -> Unit,
    onEdgeBackSideChange: (EdgeBackSide) -> Unit,
    onEdgeBackWidthCommit: (Float) -> Unit,
    onEdgeBackSwipeDistanceCommit: (Float) -> Unit,
    onEdgeBackHeightFractionCommit: (Float) -> Unit,
    onEdgeBackVerticalPositionCommit: (Float) -> Unit,
    onEdgeBackPatternSelected: (HapticPattern) -> Unit,
    onEdgeBackIntensityCommit: (Float) -> Unit,
    onEdgeBackTestHaptic: () -> Unit,
    onOpenEdgeBackCustomEditor: () -> Unit,
    onClearEdgeBackCustomSequence: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draftWidthDp by remember(settings.edgeBackWidthDp) { mutableFloatStateOf(settings.edgeBackWidthDp) }
    var draftSwipeDistanceDp by remember(settings.edgeBackSwipeDistanceDp) { mutableFloatStateOf(settings.edgeBackSwipeDistanceDp) }
    var draftHeightFraction by remember(settings.edgeBackHeightFraction) { mutableFloatStateOf(settings.edgeBackHeightFraction) }
    var draftVerticalPos by remember(settings.edgeBackVerticalPosition) { mutableFloatStateOf(settings.edgeBackVerticalPosition) }

    var previewToken by remember { mutableIntStateOf(0) }
    var showPreview by remember { mutableStateOf(false) }

    LaunchedEffect(previewToken) {
        if (previewToken > 0) {
            showPreview = true
            delay(EDGE_PREVIEW_DURATION_MS)
            showPreview = false
        }
    }

    fun triggerPreview() {
        previewToken++
    }

    Box(modifier = modifier.fillMaxSize()) {
        PetalFeatureScreen(title = stringResource(R.string.navbar_haptics_title), onBack = onBack) {
            item("hero") {
                PetalFeatureHero(
                    icon = PetalIcons.NavBar,
                    tint = FeatureColors.NavBar,
                    subtitle = "Feel every navigation gesture - home, edge back swipes, and window switches.",
                    modifier = Modifier.entrance(0),
                )
            }
            item("navbar") {
                PetalSection(title = stringResource(R.string.navbar_haptics_section), modifier = Modifier.entrance(1)) {
                    row { position ->
                        PetalGroupToggleRow(
                            icon = PetalIcons.NavBar,
                            title = stringResource(R.string.navbar_haptics_toggle_title),
                            subtitle = stringResource(R.string.navbar_haptics_toggle_subtitle),
                            checked = settings.navBarHapticEnabled,
                            onCheckedChange = onNavBarHapticEnabledChange,
                            position = position,
                            badgeShape = PetalMaterialShapes.Pentagon,
                        )
                    }
                }
            }
            item("feel") {
                PetalSection(title = "Navigation Pattern", modifier = Modifier.entrance(2)) {
                    hapticTuningRows(
                        enabled = settings.navBarHapticEnabled,
                        pattern = settings.navBarHapticPattern,
                        intensity = settings.navBarHapticIntensity,
                        customSequence = settings.navBarHapticCustomSequence,
                        onPatternSelected = onPatternSelected,
                        onIntensityCommit = onIntensityCommit,
                        onOpenCustomEditor = onOpenCustomEditor,
                        onClearCustomSequence = onClearCustomSequence,
                        testLabel = { stringResource(R.string.navbar_haptics_test) },
                        onTest = onTestHaptic,
                    )
                }
            }
            item("edge_back") {
                PetalSection(
                    title = "Edge Back Gesture",
                    description = "Replaces system side-back in the active zone with a custom circular back gesture & haptic",
                    modifier = Modifier.entrance(3),
                ) {
                    row { position ->
                        PetalGroupToggleRow(
                            icon = Icons.Rounded.Swipe,
                            title = "Custom Edge Back Gesture",
                            subtitle = "Use accessibility edge strips with custom haptic feedback",
                            checked = settings.edgeBackEnabled,
                            onCheckedChange = { enabled ->
                                onEdgeBackEnabledChange(enabled)
                                if (enabled) triggerPreview()
                            },
                            position = position,
                            badgeShape = PetalMaterialShapes.Cookie9Sided,
                            variant = PetalBadgeVariant.SECONDARY,
                        )
                    }
                    row { position ->
                        PetalGroupControlRow(
                            icon = Icons.Rounded.SwipeLeft,
                            title = "Active Edges",
                            subtitle = "Choose which screen edge triggers custom back",
                            position = position,
                            badgeShape = PetalMaterialShapes.Clover4Leaf,
                            variant = PetalBadgeVariant.TERTIARY,
                        ) {
                            PetalChoiceButtonGroup(
                                options = listOf(
                                    PetalButtonGroupItem(EdgeBackSide.LEFT, "Left"),
                                    PetalButtonGroupItem(EdgeBackSide.RIGHT, "Right"),
                                    PetalButtonGroupItem(EdgeBackSide.BOTH, "Both"),
                                ),
                                selected = settings.edgeBackSide,
                                onSelect = { side ->
                                    onEdgeBackSideChange(side)
                                    triggerPreview()
                                },
                            )
                        }
                    }
                    row { position ->
                        EdgeFloatSliderRow(
                            icon = Icons.Rounded.WidthNormal,
                            title = "Edge Touch Width",
                            subtitle = "Touch sensitivity along the sides (wider = easier to grab)",
                            value = draftWidthDp,
                            valueRange = HapticsSettings.MIN_EDGE_BACK_WIDTH_DP..HapticsSettings.MAX_EDGE_BACK_WIDTH_DP,
                            valueLabel = "${draftWidthDp.roundToInt()} dp",
                            enabled = settings.edgeBackEnabled,
                            position = position,
                            badgeShape = PetalMaterialShapes.Cookie6Sided,
                            onDraftChange = {
                                draftWidthDp = it
                                triggerPreview()
                            },
                            onCommit = { onEdgeBackWidthCommit(draftWidthDp) },
                        )
                    }
                    row { position ->
                        EdgeFloatSliderRow(
                            icon = Icons.Rounded.PanToolAlt,
                            title = "Swipe Trigger Distance",
                            subtitle = "Inward distance to arm back & vibrate (smaller = more sensitive)",
                            value = draftSwipeDistanceDp,
                            valueRange = HapticsSettings.MIN_EDGE_BACK_SWIPE_DP..HapticsSettings.MAX_EDGE_BACK_SWIPE_DP,
                            valueLabel = "${draftSwipeDistanceDp.roundToInt()} dp",
                            enabled = settings.edgeBackEnabled,
                            position = position,
                            badgeShape = PetalMaterialShapes.Sunny,
                            onDraftChange = {
                                draftSwipeDistanceDp = it
                                triggerPreview()
                            },
                            onCommit = { onEdgeBackSwipeDistanceCommit(draftSwipeDistanceDp) },
                        )
                    }
                    row { position ->
                        EdgeFloatSliderRow(
                            icon = Icons.Rounded.Height,
                            title = "Zone Height",
                            subtitle = "Percentage of screen height covered along the sides",
                            value = draftHeightFraction,
                            valueRange = HapticsSettings.MIN_EDGE_BACK_HEIGHT_FRACTION..HapticsSettings.MAX_EDGE_BACK_HEIGHT_FRACTION,
                            valueLabel = "${(draftHeightFraction * 100f).roundToInt()}%",
                            enabled = settings.edgeBackEnabled,
                            position = position,
                            badgeShape = PetalMaterialShapes.Pill,
                            onDraftChange = {
                                draftHeightFraction = it
                                triggerPreview()
                            },
                            onCommit = { onEdgeBackHeightFractionCommit(draftHeightFraction) },
                        )
                    }
                    row { position ->
                        EdgeFloatSliderRow(
                            icon = Icons.Rounded.SwapVert,
                            title = "Vertical Position",
                            subtitle = "Slide the edge zone up or down",
                            value = draftVerticalPos,
                            valueRange = 0f..1f,
                            valueLabel = "${(draftVerticalPos * 100f).roundToInt()}%",
                            enabled = settings.edgeBackEnabled,
                            position = position,
                            badgeShape = PetalMaterialShapes.Gem,
                            onDraftChange = {
                                draftVerticalPos = it
                                triggerPreview()
                            },
                            onCommit = { onEdgeBackVerticalPositionCommit(draftVerticalPos) },
                        )
                    }
                }
            }
            item("edge_back_feel") {
                PetalSection(title = "Edge Back Haptic Pattern", modifier = Modifier.entrance(4)) {
                    hapticTuningRows(
                        enabled = settings.edgeBackEnabled,
                        pattern = settings.edgeBackPattern,
                        intensity = settings.edgeBackIntensity,
                        customSequence = settings.edgeBackCustomSequence,
                        onPatternSelected = onEdgeBackPatternSelected,
                        onIntensityCommit = onEdgeBackIntensityCommit,
                        onOpenCustomEditor = onOpenEdgeBackCustomEditor,
                        onClearCustomSequence = onClearEdgeBackCustomSequence,
                        testLabel = { "Test Edge Back Haptic" },
                        onTest = onEdgeBackTestHaptic,
                    )
                }
            }
            item("reset") {
                PetalResetFooter(
                    onReset = onResetToDefaults,
                    label = stringResource(R.string.reset_to_defaults),
                    modifier = Modifier.entrance(5),
                )
            }
        }

        EdgeBackPreviewOverlay(
            visible = showPreview,
            side = settings.edgeBackSide,
            widthDp = draftWidthDp,
            swipeDistanceDp = draftSwipeDistanceDp,
            heightFraction = draftHeightFraction,
            verticalPosition = draftVerticalPos,
        )
    }
}

@Composable
private fun EdgeFloatSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    enabled: Boolean,
    position: PetalGroupPosition,
    badgeShape: com.hapticks.app.ui.theme.ExpressiveShapeHolder,
    onDraftChange: (Float) -> Unit,
    onCommit: () -> Unit,
) {
    val context = LocalContext.current
    var lastBucket by remember(valueRange) {
        mutableIntStateOf((((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)) * 12f).roundToInt())
    }
    PetalSliderRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        valueLabel = valueLabel,
        value = value,
        valueRange = valueRange,
        onValueChange = { next ->
            onDraftChange(next)
            val bucket = (((next - valueRange.start) / (valueRange.endInclusive - valueRange.start)) * 12f).roundToInt()
            if (bucket != lastBucket) {
                lastBucket = bucket
                context.performHapticSliderTick()
            }
        },
        onValueChangeFinished = onCommit,
        position = position,
        enabled = enabled,
        badgeShape = badgeShape,
    )
}

@Composable
private fun EdgeBackPreviewOverlay(
    visible: Boolean,
    side: EdgeBackSide,
    widthDp: Float,
    swipeDistanceDp: Float,
    heightFraction: Float,
    verticalPosition: Float,
) {
    val infinite = rememberInfiniteTransition(label = "edgePreviewLoop")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "edgePreviewPulse",
    )
    val nudge by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "edgePreviewBubble",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(320)),
        modifier = Modifier.fillMaxSize(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenHeightDp = maxHeight.value
            val heightDp = (screenHeightDp * heightFraction).coerceIn(48f, screenHeightDp * 0.95f)
            val maxTopDp = (screenHeightDp - heightDp).coerceAtLeast(0f)
            val topDp = (maxTopDp * verticalPosition).coerceIn(0f, maxTopDp)
            val showLeft = side == EdgeBackSide.BOTH || side == EdgeBackSide.LEFT
            val showRight = side == EdgeBackSide.BOTH || side == EdgeBackSide.RIGHT

            // Top badge indicating temporary 2s preview
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Edge Zone Preview · 2s",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (showLeft) {
                EdgeZonePreviewSide(
                    isLeft = true,
                    topDp = topDp,
                    widthDp = widthDp,
                    swipeDistanceDp = swipeDistanceDp,
                    heightDp = heightDp,
                    pulse = pulse,
                    nudge = nudge,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
            if (showRight) {
                EdgeZonePreviewSide(
                    isLeft = false,
                    topDp = topDp,
                    widthDp = widthDp,
                    swipeDistanceDp = swipeDistanceDp,
                    heightDp = heightDp,
                    pulse = pulse,
                    nudge = nudge,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
    }
}

@Composable
private fun EdgeZonePreviewSide(
    isLeft: Boolean,
    topDp: Float,
    widthDp: Float,
    swipeDistanceDp: Float,
    heightDp: Float,
    pulse: Float,
    nudge: Float,
    modifier: Modifier = Modifier,
) {
    val zoneShape = if (isLeft) {
        RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
    }
    val guideShape = if (isLeft) {
        RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
    } else {
        RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
    }

    Box(
        modifier = modifier
            .padding(top = topDp.dp)
            .width(swipeDistanceDp.dp.coerceAtLeast(widthDp.dp) + 32.dp)
            .height(heightDp.dp),
    ) {
        // Inward swipe distance guide
        Box(
            modifier = Modifier
                .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .width(swipeDistanceDp.dp)
                .height(heightDp.dp)
                .clip(guideShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f + pulse * 0.06f))
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    guideShape,
                ),
        )

        // Touch-sensitive edge strip
        Box(
            modifier = Modifier
                .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .width(widthDp.dp)
                .height(heightDp.dp)
                .clip(zoneShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.34f + pulse * 0.14f))
                .border(
                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                    zoneShape,
                ),
        )

        // Lively animated circular back icon preview
        val bubbleTravelPx = (swipeDistanceDp * 0.55f + nudge * 12f) * (if (isLeft) 1f else -1f)
        Box(
            modifier = Modifier
                .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .offset { IntOffset((bubbleTravelPx * density).roundToInt(), 0) }
                .scale(0.88f + nudge * 0.14f)
                .size(40.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .border(1.5.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
