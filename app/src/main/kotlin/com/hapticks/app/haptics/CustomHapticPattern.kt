package com.hapticks.app.haptics

/**
 * A recorded haptic beat: timestamp relative to recording start (ms) + amplitude 0..255.
 */
data class HapticBeat(val offsetMs: Long, val amplitude: Int)

/**
 * A merged playback segment. Consecutive beats recorded during a continuous hold are merged into
 * a single unbroken vibration segment so playback has zero gaps.
 */
data class HapticSegment(val startMs: Long, val durationMs: Long, val amplitude: Int)

/**
 * A user-recorded haptic sequence. Empty = not set.
 */
data class CustomHapticSequence(val beats: List<HapticBeat> = emptyList()) {
    val isEmpty: Boolean get() = beats.isEmpty()
    val durationMs: Long get() = beats.maxOfOrNull { it.offsetMs + 80L } ?: 0L

    fun toMergedSegments(beatDurationMs: Long = 60L, maxGapMs: Long = 45L): List<HapticSegment> {
        if (beats.isEmpty()) return emptyList()
        val sorted = beats.sortedBy { it.offsetMs }
        val segments = mutableListOf<HapticSegment>()
        var segStart = sorted[0].offsetMs
        var segEnd = segStart + beatDurationMs
        var segAmp = sorted[0].amplitude.coerceIn(1, 255)

        for (i in 1 until sorted.size) {
            val beat = sorted[i]
            if (beat.offsetMs <= segEnd + maxGapMs) {
                segEnd = maxOf(segEnd, beat.offsetMs + beatDurationMs)
                segAmp = maxOf(segAmp, beat.amplitude.coerceIn(1, 255))
            } else {
                segments.add(HapticSegment(segStart, (segEnd - segStart).coerceAtLeast(beatDurationMs), segAmp))
                segStart = beat.offsetMs
                segEnd = segStart + beatDurationMs
                segAmp = beat.amplitude.coerceIn(1, 255)
            }
        }
        segments.add(HapticSegment(segStart, (segEnd - segStart).coerceAtLeast(beatDurationMs), segAmp))
        return segments
    }
}
