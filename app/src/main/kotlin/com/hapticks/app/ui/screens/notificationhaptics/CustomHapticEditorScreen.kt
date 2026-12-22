package com.hapticks.app.ui.screens.notificationhaptics

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hapticks.app.haptics.CustomHapticSequence
import com.hapticks.app.haptics.HapticBeat
import com.hapticks.app.ui.components.PetalButton
import com.hapticks.app.ui.components.PetalButtonStyle
import com.hapticks.app.ui.components.PetalCollapsingTopAppBar
import com.hapticks.app.ui.components.PetalContainmentDefaults
import com.hapticks.app.ui.components.PetalSlider
import com.hapticks.app.ui.haptics.performHapticSliderTick
import com.hapticks.app.ui.haptics.slider01ToTickIndex
import com.hapticks.app.ui.theme.PetalIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class RecorderPhase { IDLE, COUNTDOWN, RECORDING }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomHapticEditorScreen(
    label: String,
    initialSequence: CustomHapticSequence,
    onSave: (CustomHapticSequence) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val vibrator = remember(ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    var beats by remember(initialSequence) {
        mutableStateOf(initialSequence.beats.sortedBy { it.offsetMs })
    }

    var isRecording by remember { mutableStateOf(false) }
    var recordingStartMs by remember { mutableLongStateOf(0L) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var recordStrength by remember { mutableFloatStateOf(0.8f) }
    var lastStrengthTick by remember { mutableIntStateOf(slider01ToTickIndex(0.8f)) }

    var isCountingDown by remember { mutableStateOf(false) }
    var countdownValue by remember { mutableIntStateOf(3) }

    var isPlaying by remember { mutableStateOf(false) }
    var previewJob by remember { mutableStateOf<Job?>(null) }
    var expandedIndex by remember { mutableIntStateOf(-1) }

    DisposableEffect(Unit) {
        onDispose {
            previewJob?.cancel()
            vibrator.cancel()
        }
    }

    // Speed adjustment state (0.5x slow .. 2.0x fast, 1.0x normal)
    var speedFactor by remember(initialSequence) { mutableFloatStateOf(1.0f) }
    var speedAnchorBeats by remember(initialSequence) { mutableStateOf(beats) }
    var lastSpeedTick by remember { mutableIntStateOf(10) }

    var trimResetVersion by remember { mutableIntStateOf(0) }

    fun updateBeatsAndResetSpeed(newBeats: List<HapticBeat>) {
        beats = newBeats
        speedAnchorBeats = newBeats
        speedFactor = 1.0f
        lastSpeedTick = 10
        trimResetVersion++
        if (newBeats.isEmpty()) {
            elapsedMs = 0L
            expandedIndex = -1
        }
    }

    // Trim state synced to the current sequence span (0..maxBeatOffsetMs)
    val maxBeatOffsetMs = beats.maxOfOrNull { it.offsetMs } ?: 0L
    val safeMaxOffsetF = maxBeatOffsetMs.toFloat().coerceAtLeast(1f)
    var trimRange by remember(maxBeatOffsetMs, trimResetVersion) {
        mutableStateOf(0f..safeMaxOffsetF)
    }
    var lastTrimTickStart by remember { mutableIntStateOf(0) }
    var lastTrimTickEnd by remember { mutableIntStateOf(0) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                withFrameMillis {
                    elapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
                }
            }
        }
    }

    val safeTrimStartF = trimRange.start.coerceIn(0f, safeMaxOffsetF)
    val safeTrimEndF = trimRange.endInclusive.coerceIn(safeTrimStartF, safeMaxOffsetF)
    val safeTrimRange = safeTrimStartF..safeTrimEndF
    val trimStartMs = safeTrimStartF.roundToInt().toLong().coerceIn(0L, maxBeatOffsetMs)
    val trimEndMs = safeTrimEndF.roundToInt().toLong().coerceIn(trimStartMs, maxBeatOffsetMs)
    val hasTrimSelection = maxBeatOffsetMs > 0L && (trimStartMs > 0L || trimEndMs < maxBeatOffsetMs)
    val keptBeatCount = if (beats.isEmpty()) 0 else beats.count { it.offsetMs in trimStartMs..trimEndMs }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PetalCollapsingTopAppBar(
                title = "Edit ${label.replaceFirstChar { it.uppercaseChar() }} Haptic",
                scrollBehavior = scrollBehavior,
                onNavigateBack = onBack,
            )
        },
        bottomBar = {
            BottomAppBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PetalButton(
                        onClick = {
                            if (isPlaying) {
                                previewJob?.cancel()
                                previewJob = null
                                vibrator.cancel()
                                isPlaying = false
                            } else if (beats.isNotEmpty()) {
                                isPlaying = true
                                previewJob = scope.launch {
                                    try {
                                        playCustomSequence(vibrator, CustomHapticSequence(beats))
                                    } finally {
                                        isPlaying = false
                                        previewJob = null
                                    }
                                }
                            }
                        },
                        enabled = !isRecording && !isCountingDown && beats.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        style = if (isPlaying) PetalButtonStyle.TONAL else PetalButtonStyle.OUTLINED,
                    ) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(if (isPlaying) "Stop" else "Preview")
                    }
                    PetalButton(
                        onClick = {
                            onSave(CustomHapticSequence(beats))
                            onBack()
                        },
                        enabled = beats.isNotEmpty() && !isRecording && !isCountingDown,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Save")
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Fixed Timeline container — stays pinned and does not scroll
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 10.dp),
            ) {
                TimelineCard(
                    beats = beats,
                    elapsedMs = elapsedMs,
                    isRecording = isRecording,
                    maxBeatOffsetMs = maxBeatOffsetMs,
                    trimStartMs = trimStartMs,
                    trimEndMs = trimEndMs,
                    hasTrimSelection = hasTrimSelection,
                    onTapToAdd = { offsetMs ->
                        if (isRecording || isCountingDown) return@TimelineCard
                        val amp = (recordStrength * 255f).roundToInt().coerceIn(1, 255)
                        updateBeatsAndResetSpeed((beats + HapticBeat(offsetMs, amp)).sortedBy { it.offsetMs })
                        vibrator.vibrate(VibrationEffect.createOneShot(40, amp))
                    },
                )
            }

            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item("rec_controls") {
                    RecordingControlsCard(
                        isRecording = isRecording,
                        isCountingDown = isCountingDown,
                        countdownValue = countdownValue,
                        elapsedMs = elapsedMs,
                        hasBeats = beats.isNotEmpty(),
                        strength = recordStrength,
                        onStrengthChange = {
                            recordStrength = it
                            val t = slider01ToTickIndex(it)
                            if (t != lastStrengthTick) {
                                lastStrengthTick = t
                                ctx.performHapticSliderTick()
                            }
                        },
                        onTapBeat = { shouldVibrate ->
                            val offsetMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
                            val amp = (recordStrength * 255f).roundToInt().coerceIn(1, 255)
                            updateBeatsAndResetSpeed((beats + HapticBeat(offsetMs, amp)).sortedBy { it.offsetMs })
                            if (shouldVibrate) {
                                vibrator.vibrate(VibrationEffect.createOneShot(60, amp))
                            }
                        },
                        onStartStop = {
                            if (!isRecording && !isCountingDown) {
                                isCountingDown = true
                                countdownValue = 3
                                scope.launch {
                                    for (i in 3 downTo 1) {
                                        countdownValue = i
                                        vibrator.vibrate(VibrationEffect.createOneShot(80, if (i == 1) 200 else 120))
                                        delay(1000L)
                                        if (!isCountingDown) return@launch
                                    }
                                    isCountingDown = false
                                    recordingStartMs = System.currentTimeMillis()
                                    elapsedMs = 0L
                                    isRecording = true
                                    vibrator.vibrate(VibrationEffect.createOneShot(120, 255))
                                }
                            } else if (isCountingDown) {
                                isCountingDown = false
                                countdownValue = 3
                            } else {
                                isRecording = false
                            }
                        },
                        onClear = {
                            updateBeatsAndResetSpeed(emptyList())
                            elapsedMs = 0L
                            expandedIndex = -1
                        },
                        vibrator = vibrator,
                    )
                }

                if (beats.isNotEmpty() && maxBeatOffsetMs > 0L && !isRecording) {
                    item("trim_card") {
                        TrimCard(
                            totalBeats = beats.size,
                            maxBeatOffsetMs = maxBeatOffsetMs,
                            trimStartMs = trimStartMs,
                            trimEndMs = trimEndMs,
                            trimRange = safeTrimRange,
                            hasTrimSelection = hasTrimSelection,
                            keptBeatCount = keptBeatCount,
                            onTrimRangeChange = { newRange ->
                                val s = newRange.start.coerceIn(0f, safeMaxOffsetF)
                                val e = newRange.endInclusive.coerceIn(s, safeMaxOffsetF)
                                trimRange = s..e
                                val sTick = (s / 50f).toInt()
                                val eTick = (e / 50f).toInt()
                                if (sTick != lastTrimTickStart || eTick != lastTrimTickEnd) {
                                    lastTrimTickStart = sTick
                                    lastTrimTickEnd = eTick
                                    ctx.performHapticSliderTick()
                                }
                            },
                            onResetTrim = {
                                trimResetVersion++
                            },
                            onApplyTrim = {
                                if (keptBeatCount > 0) {
                                    val trimmed = beats
                                        .filter { it.offsetMs in trimStartMs..trimEndMs }
                                        .map { it.copy(offsetMs = (it.offsetMs - trimStartMs).coerceAtLeast(0L)) }
                                    updateBeatsAndResetSpeed(trimmed)
                                    elapsedMs = 0L
                                    trimResetVersion++
                                    expandedIndex = -1
                                    ctx.performHapticSliderTick()
                                }
                            },
                        )
                    }
                }

                if (beats.isNotEmpty() && !isRecording) {
                    item("speed_card") {
                        SpeedCard(
                            speedFactor = speedFactor,
                            onSpeedChange = { rawSpeed ->
                                val snapped = ((rawSpeed * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
                                speedFactor = snapped
                                val tick = (snapped * 10f).roundToInt()
                                if (tick != lastSpeedTick) {
                                    lastSpeedTick = tick
                                    ctx.performHapticSliderTick()
                                }
                                beats = speedAnchorBeats.map { beat ->
                                    beat.copy(offsetMs = (beat.offsetMs / snapped).roundToInt().toLong().coerceAtLeast(0L))
                                }
                                trimResetVersion++
                                expandedIndex = -1
                            },
                        )
                    }
                }

                if (beats.isNotEmpty()) {
                    item("list_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    "Beats (${beats.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Expand any beat to fine-tune timing or strength",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PetalButton(
                                onClick = {
                                    val lastOffset = beats.lastOrNull()?.offsetMs ?: 0L
                                    val amp = (recordStrength * 255f).roundToInt().coerceIn(1, 255)
                                    updateBeatsAndResetSpeed(beats + HapticBeat(lastOffset + 250L, amp))
                                    vibrator.vibrate(VibrationEffect.createOneShot(60, amp))
                                },
                                enabled = !isRecording && !isCountingDown,
                                style = PetalButtonStyle.TONAL,
                                height = 36.dp,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Add", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    itemsIndexed(beats, key = { idx, beat -> "${idx}_${beat.offsetMs}" }) { index, beat ->
                        BeatEditorRow(
                            index = index,
                            beat = beat,
                            isExpanded = expandedIndex == index,
                            prevBeatOffsetMs = beats.getOrNull(index - 1)?.offsetMs,
                            nextBeatOffsetMs = beats.getOrNull(index + 1)?.offsetMs,
                            onToggleExpand = { expandedIndex = if (expandedIndex == index) -1 else index },
                            onOffsetChange = { newOffset ->
                                updateBeatsAndResetSpeed(
                                    beats.toMutableList().also { it[index] = beat.copy(offsetMs = newOffset) }.sortedBy { it.offsetMs },
                                )
                                expandedIndex = -1
                            },
                            onAmplitudeChange = { newAmp ->
                                updateBeatsAndResetSpeed(
                                    beats.toMutableList().also { it[index] = beat.copy(amplitude = newAmp) },
                                )
                            },
                            onDelete = {
                                updateBeatsAndResetSpeed(beats.toMutableList().also { it.removeAt(index) })
                                if (expandedIndex >= beats.size) expandedIndex = -1
                            },
                            onPreview = {
                                vibrator.vibrate(VibrationEffect.createOneShot(80, beat.amplitude.coerceIn(1, 255)))
                            },
                        )
                    }
                }

                item("bottom_space") { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun TimelineCard(
    beats: List<HapticBeat>,
    elapsedMs: Long,
    isRecording: Boolean,
    maxBeatOffsetMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    hasTrimSelection: Boolean,
    onTapToAdd: (offsetMs: Long) -> Unit,
) {
    val totalMs = when {
        isRecording -> maxOf(elapsedMs + 300L, maxBeatOffsetMs + 300L, 3000L)
        beats.isEmpty() || maxBeatOffsetMs == 0L -> 3000L
        else -> maxBeatOffsetMs
    }
    val dpPerMs = 0.12f // Fixed 120.dp per second so beats never shrink as recording grows
    val scrollState = rememberScrollState()

    LaunchedEffect(isRecording) {
        if (isRecording) {
            snapshotFlow { scrollState.maxValue }.collect { max ->
                if (max > 0) scrollState.scrollTo(max)
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = PetalContainmentDefaults.shape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        PetalIcons.Timeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Timeline",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    if (isRecording) "${"%.1f".format(elapsedMs / 1000f)}s"
                    else "${"%.1f".format(totalMs / 1000f)}s · tap to add",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Fixed-scale horizontally scrollable timeline canvas
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                val viewportWidthDp = maxWidth
                val contentSpanMs = maxOf(totalMs, ((viewportWidthDp.value - 16f) / dpPerMs).roundToInt().toLong().coerceAtLeast(1000L))
                val contentWidthDp = maxOf(viewportWidthDp, (contentSpanMs * dpPerMs).dp + 16.dp)

                Box(
                    modifier = Modifier
                        .horizontalScroll(scrollState)
                        .width(contentWidthDp)
                        .fillMaxHeight()
                        .pointerInput(isRecording) {
                            detectTapGestures { offset ->
                                if (!isRecording) {
                                    val padPx = 8.dp.toPx()
                                    val pxPerMs = dpPerMs.dp.toPx().coerceAtLeast(0.01f)
                                    val offsetMs = ((offset.x - padPx) / pxPerMs).roundToInt().toLong().coerceAtLeast(0L)
                                    onTapToAdd(offsetMs)
                                }
                            }
                        },
                ) {
                    // Fixed-interval vertical grid lines every 500ms
                    val stepCount = (contentSpanMs / 500L).toInt()
                    for (i in 1..stepCount) {
                        val xDp = 8.dp + (i * 500L * dpPerMs).dp
                        val isSecond = i % 2 == 0
                        Box(
                            modifier = Modifier
                                .offset(x = xDp)
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(
                                    MaterialTheme.colorScheme.outlineVariant.copy(
                                        alpha = if (isSecond) 0.4f else 0.18f,
                                    ),
                                ),
                        )
                    }

                    // Beat bars at fixed scale
                    beats.forEachIndexed { idx, beat ->
                        val xDp = 5.dp + (beat.offsetMs * dpPerMs).dp
                        val heightFraction = (beat.amplitude / 255f).coerceIn(0.18f, 0.82f)
                        val inTrim = beat.offsetMs in trimStartMs..trimEndMs
                        val barColor = amplitudeToColor(beat.amplitude, MaterialTheme.colorScheme)
                            .copy(alpha = if (inTrim) 1f else 0.3f)

                        Box(
                            modifier = Modifier
                                .offset(x = xDp)
                                .width(6.dp)
                                .fillMaxHeight(heightFraction)
                                .align(Alignment.BottomStart)
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(barColor),
                        )
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = barColor,
                            modifier = Modifier
                                .offset(x = xDp, y = 4.dp)
                                .align(Alignment.TopStart),
                        )
                    }

                    // Live recording playhead (frame-synced via IntOffset for smooth movement)
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .offset {
                                    val xPx = 8.dp.toPx() + elapsedMs * dpPerMs.dp.toPx()
                                    IntOffset(xPx.roundToInt(), 0)
                                }
                                .fillMaxHeight()
                                .width(2.dp)
                                .align(Alignment.CenterStart)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }

                    // Visual trim masks for start (left) and end (right)
                    if (beats.isNotEmpty() && maxBeatOffsetMs > 0L && hasTrimSelection && !isRecording) {
                        val startXDp = 8.dp + (trimStartMs * dpPerMs).dp
                        val endXDp = 8.dp + (trimEndMs * dpPerMs).dp

                        if (trimStartMs > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(startXDp)
                                    .align(Alignment.CenterStart)
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f)),
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = startXDp)
                                    .fillMaxHeight()
                                    .width(2.dp)
                                    .align(Alignment.CenterStart)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }

                        if (trimEndMs < maxBeatOffsetMs) {
                            val rightMaskWidth = (contentWidthDp - endXDp).coerceAtLeast(0.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(rightMaskWidth)
                                    .align(Alignment.CenterEnd)
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f)),
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = endXDp)
                                    .fillMaxHeight()
                                    .width(2.dp)
                                    .align(Alignment.CenterStart)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                }

                if (beats.isEmpty() && !isRecording) {
                    Text(
                        "Tap anywhere here to place a beat, or use the recorder below",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 20.dp),
                    )
                }
            }

            // Horizontal scroll indicator
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                val trackWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val maxScroll = scrollState.maxValue.toFloat()
                if (maxScroll > 0f) {
                    val thumbFraction = (trackWidthPx / (trackWidthPx + maxScroll)).coerceIn(0.16f, 0.92f)
                    val thumbWidthPx = trackWidthPx * thumbFraction
                    val scrollFraction = (scrollState.value.toFloat() / maxScroll).coerceIn(0f, 1f)
                    val offsetPx = ((trackWidthPx - thumbWidthPx) * scrollFraction).roundToInt()
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetPx, 0) }
                            .width(with(LocalDensity.current) { thumbWidthPx.toDp() })
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrimCard(
    totalBeats: Int,
    maxBeatOffsetMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    trimRange: ClosedFloatingPointRange<Float>,
    hasTrimSelection: Boolean,
    keptBeatCount: Int,
    onTrimRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    onResetTrim: () -> Unit,
    onApplyTrim: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = PetalContainmentDefaults.shape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.ContentCut,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Trim Start & End",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape) {
                    Text(
                        "${trimStartMs}ms – ${trimEndMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            RangeSlider(
                value = trimRange,
                onValueChange = onTrimRangeChange,
                valueRange = 0f..maxBeatOffsetMs.toFloat(),
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
            )

            Text(
                text = if (keptBeatCount == 0) "No beats in selected range"
                else "Keeping $keptBeatCount of $totalBeats beats",
                style = MaterialTheme.typography.bodySmall,
                color = if (keptBeatCount == 0) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasTrimSelection) {
                    PetalButton(
                        onClick = onResetTrim,
                        style = PetalButtonStyle.OUTLINED,
                        modifier = Modifier.weight(1f),
                        height = 42.dp,
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Reset", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                PetalButton(
                    onClick = onApplyTrim,
                    enabled = hasTrimSelection && keptBeatCount > 0,
                    style = PetalButtonStyle.TONAL,
                    modifier = Modifier.weight(1f),
                    height = 42.dp,
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Apply Trim", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SpeedCard(
    speedFactor: Float,
    onSpeedChange: (Float) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = PetalContainmentDefaults.shape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Speed",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    color = if (speedFactor == 1.0f) MaterialTheme.colorScheme.surfaceContainerHighest
                    else MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    onClick = { if (speedFactor != 1.0f) onSpeedChange(1.0f) },
                ) {
                    Text(
                        text = if (speedFactor == 1.0f) "1.0× (Normal)" else "${"%.1f".format(speedFactor)}× · Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (speedFactor == 1.0f) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            PetalSlider(
                value = speedFactor,
                onValueChange = onSpeedChange,
                valueRange = 0.5f..2.0f,
                steps = 14,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Slow (0.5×)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("1.0×", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Fast (2.0×)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecordingControlsCard(
    isRecording: Boolean,
    isCountingDown: Boolean,
    countdownValue: Int,
    elapsedMs: Long,
    hasBeats: Boolean,
    strength: Float,
    onStrengthChange: (Float) -> Unit,
    onTapBeat: (shouldVibrate: Boolean) -> Unit,
    onStartStop: () -> Unit,
    onClear: () -> Unit,
    vibrator: Vibrator,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "rec_pulse")
    val recDotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "rec_dot",
    )
    val countdownScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cd_scale",
    )

    val phase = when {
        isCountingDown -> RecorderPhase.COUNTDOWN
        isRecording -> RecorderPhase.RECORDING
        else -> RecorderPhase.IDLE
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = PetalContainmentDefaults.shape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row with fixed-height status badge so it never shifts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = when (phase) {
                            RecorderPhase.RECORDING -> MaterialTheme.colorScheme.error.copy(alpha = recDotAlpha)
                            RecorderPhase.COUNTDOWN -> MaterialTheme.colorScheme.tertiary.copy(alpha = recDotAlpha)
                            RecorderPhase.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        "Recorder",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Crossfade(targetState = phase, animationSpec = tween(160), label = "status_badge") { currentPhase ->
                    when (currentPhase) {
                        RecorderPhase.RECORDING -> Surface(color = MaterialTheme.colorScheme.errorContainer, shape = CircleShape) {
                            Text(
                                "REC  ${"%.1f".format(elapsedMs / 1000f)}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        RecorderPhase.COUNTDOWN -> Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                            Text(
                                "Starting in $countdownValue",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        RecorderPhase.IDLE -> Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape) {
                            Text(
                                "Ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Fixed-height interactive stage: never jumps or changes height during 3, 2, 1 or recording
            var isPadPressed by remember { mutableStateOf(false) }
            val padScope = rememberCoroutineScope()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        when (phase) {
                            RecorderPhase.RECORDING -> MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = if (isPadPressed) 0.95f else 0.6f,
                            )
                            RecorderPhase.COUNTDOWN -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                            RecorderPhase.IDLE -> MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = if (isPadPressed) 0.55f else 0.35f,
                            )
                        },
                    )
                    .pointerInput(phase) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            isPadPressed = true
                            when (phase) {
                                RecorderPhase.IDLE, RecorderPhase.COUNTDOWN -> {
                                    val up = waitForUpOrCancellation()
                                    isPadPressed = false
                                    if (up != null) onStartStop()
                                }
                                RecorderPhase.RECORDING -> {
                                    onTapBeat(true)
                                    var holdStarted = false
                                    val holdJob = padScope.launch {
                                        delay(55L)
                                        holdStarted = true
                                        val amp = (strength * 255f).roundToInt().coerceIn(1, 255)
                                        vibrator.vibrate(VibrationEffect.createOneShot(15_000L, amp))
                                        while (isActive) {
                                            delay(70L)
                                            onTapBeat(false)
                                        }
                                    }
                                    waitForUpOrCancellation()
                                    holdJob.cancel()
                                    if (holdStarted) {
                                        vibrator.cancel()
                                    }
                                    isPadPressed = false
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(targetState = phase, animationSpec = tween(160), label = "rec_stage") { currentPhase ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        when (currentPhase) {
                            RecorderPhase.COUNTDOWN -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = countdownValue.toString(),
                                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 52.sp),
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = countdownScale
                                            scaleY = countdownScale
                                        },
                                    )
                                    Text(
                                        "Get ready to tap beats… (tap to cancel)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                            RecorderPhase.RECORDING -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        "TAP OR HOLD HERE",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Tap for single beats · hold for continuous vibration",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            RecorderPhase.IDLE -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                    Text(
                                        "Tap here or press Record",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "3-second countdown before recording starts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Strength slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(PetalIcons.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text("Strength", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp))
                PetalSlider(
                    value = strength,
                    onValueChange = onStrengthChange,
                    valueRange = 0.1f..1f,
                    steps = 17,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                )
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                    Text(
                        "${(strength * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PetalButton(
                    onClick = onStartStop,
                    modifier = Modifier.weight(1f),
                    height = 48.dp,
                    style = when (phase) {
                        RecorderPhase.IDLE -> PetalButtonStyle.FILLED
                        RecorderPhase.COUNTDOWN -> PetalButtonStyle.TONAL
                        RecorderPhase.RECORDING -> PetalButtonStyle.FILLED
                    },
                ) {
                    Icon(
                        imageVector = when (phase) {
                            RecorderPhase.RECORDING -> Icons.Rounded.Stop
                            RecorderPhase.COUNTDOWN -> PetalIcons.Close
                            RecorderPhase.IDLE -> Icons.Rounded.FiberManualRecord
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        when (phase) {
                            RecorderPhase.RECORDING -> "Stop Recording"
                            RecorderPhase.COUNTDOWN -> "Cancel Countdown"
                            RecorderPhase.IDLE -> "Record"
                        },
                    )
                }

                IconButton(
                    onClick = onClear,
                    enabled = hasBeats && phase == RecorderPhase.IDLE,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (hasBeats && phase == RecorderPhase.IDLE) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ),
                ) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear all",
                        tint = if (hasBeats && phase == RecorderPhase.IDLE) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BeatEditorRow(
    index: Int,
    beat: HapticBeat,
    isExpanded: Boolean,
    prevBeatOffsetMs: Long?,
    nextBeatOffsetMs: Long?,
    onToggleExpand: () -> Unit,
    onOffsetChange: (Long) -> Unit,
    onAmplitudeChange: (Int) -> Unit,
    onDelete: () -> Unit,
    onPreview: () -> Unit,
) {
    val ctx = LocalContext.current
    val containerColor by animateColorAsState(
        if (isExpanded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        spring(stiffness = 300f),
        label = "bc",
    )
    val barColor = amplitudeToColor(beat.amplitude, MaterialTheme.colorScheme)

    Surface(color = containerColor, shape = PetalContainmentDefaults.shape, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(barColor.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = barColor, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Text("${beat.offsetMs}ms", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                    Text("Strength ${(beat.amplitude / 255f * 100f).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(beat.amplitude / 255f)
                            .clip(RoundedCornerShape(2.dp))
                            .background(barColor),
                    )
                }
                IconButton(onClick = onPreview, modifier = Modifier.size(34.dp)) {
                    Icon(PetalIcons.Vibration, "Preview", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onToggleExpand, modifier = Modifier.size(34.dp)) {
                    Icon(if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(PetalIcons.Close, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }

            AnimatedVisibility(visible = isExpanded, enter = expandVertically(), exit = shrinkVertically()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    var offsetDraft by remember(beat.offsetMs) { mutableLongStateOf(beat.offsetMs) }
                    var offsetTick by remember { mutableIntStateOf(0) }
                    val minOffset = (prevBeatOffsetMs?.plus(10L)) ?: 0L
                    val maxOffset = (nextBeatOffsetMs?.minus(10L)) ?: (beat.offsetMs + 5000L)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text("Time offset", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                                Text("${offsetDraft}ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                            }
                        }
                        PetalSlider(
                            value = offsetDraft.toFloat(),
                            onValueChange = {
                                offsetDraft = it.toLong()
                                val t = (it / 100).toInt()
                                if (t != offsetTick) {
                                    offsetTick = t
                                    ctx.performHapticSliderTick()
                                }
                            },
                            onValueChangeFinished = { onOffsetChange(offsetDraft) },
                            valueRange = minOffset.toFloat()..maxOffset.toFloat().coerceAtLeast((minOffset + 10).toFloat()),
                            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary, inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${minOffset}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${maxOffset}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    var ampDraft by remember(beat.amplitude) { mutableIntStateOf(beat.amplitude) }
                    var ampTick by remember { mutableIntStateOf(0) }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(PetalIcons.Vibration, null, tint = amplitudeToColor(ampDraft, MaterialTheme.colorScheme), modifier = Modifier.size(16.dp))
                                Text("Strength", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Surface(color = amplitudeToColor(ampDraft, MaterialTheme.colorScheme).copy(alpha = 0.15f), shape = CircleShape) {
                                Text("${(ampDraft / 255f * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = amplitudeToColor(ampDraft, MaterialTheme.colorScheme), modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp), fontWeight = FontWeight.Bold)
                            }
                        }
                        PetalSlider(
                            value = ampDraft.toFloat(),
                            onValueChange = {
                                ampDraft = it.roundToInt().coerceIn(1, 255)
                                val t = it.toInt() / 10
                                if (t != ampTick) {
                                    ampTick = t
                                    ctx.performHapticSliderTick()
                                }
                            },
                            onValueChangeFinished = { onAmplitudeChange(ampDraft) },
                            valueRange = 1f..255f,
                            steps = 25,
                            colors = SliderDefaults.colors(thumbColor = amplitudeToColor(ampDraft, MaterialTheme.colorScheme), activeTrackColor = amplitudeToColor(ampDraft, MaterialTheme.colorScheme), inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Soft", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Strong", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun amplitudeToColor(amplitude: Int, colorScheme: ColorScheme = MaterialTheme.colorScheme): Color {
    val fraction = amplitude / 255f
    return when {
        fraction < 0.35f -> colorScheme.tertiary
        fraction < 0.65f -> colorScheme.secondary
        else -> colorScheme.primary
    }
}

suspend fun playCustomSequence(vibrator: Vibrator, seq: CustomHapticSequence) {
    val segments = seq.toMergedSegments()
    if (segments.isEmpty()) return
    val startMs = System.currentTimeMillis()
    for (seg in segments) {
        val elapsed = System.currentTimeMillis() - startMs
        val wait = seg.startMs - elapsed
        if (wait > 0) delay(wait)
        vibrator.vibrate(VibrationEffect.createOneShot(seg.durationMs, seg.amplitude))
    }
    val lastEnd = segments.last().let { it.startMs + it.durationMs }
    val remaining = lastEnd - (System.currentTimeMillis() - startMs)
    if (remaining > 0) delay(remaining)
}
