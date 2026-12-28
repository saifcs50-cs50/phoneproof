package com.phoneproof.diagnostics.tests.auto

import com.phoneproof.diagnostics.model.Severity
import kotlin.math.abs

internal enum class ResolutionMatch {
    SAME,

    /** Same shape, fewer pixels: what Android reports when the owner picks FHD+ on a QHD+ phone. */
    LOWER_SETTING,
    DIFFERENT,
}

/** Compares the screen with the catalogue in either orientation. */
internal fun compareResolution(expected: Pair<Int, Int>, measured: Pair<Int, Int>): ResolutionMatch {
    val (expectedShort, expectedLong) = expected.toList().sorted()
    val (measuredShort, measuredLong) = measured.toList().sorted()
    if (expectedShort == measuredShort && expectedLong == measuredLong) return ResolutionMatch.SAME

    val isSameShape = abs(
        measuredShort.toDouble() / measuredLong - expectedShort.toDouble() / expectedLong,
    ) < SHAPE_TOLERANCE
    return if (isSameShape && measuredLong < expectedLong) ResolutionMatch.LOWER_SETTING else ResolutionMatch.DIFFERENT
}

/** Nobody has checked an unverified row, so a mismatch against it cannot be worth more than MINOR. */
internal fun mismatchSeverity(severity: Severity, isRowVerified: Boolean): Severity =
    if (isRowVerified) severity else minOf(severity, Severity.MINOR)

private const val SHAPE_TOLERANCE = 0.005
