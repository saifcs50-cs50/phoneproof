package com.phoneproof.diagnostics.tests.auto

import kotlin.math.abs

/**
 * Why charging speed cannot be judged right now, or null when it can.
 *
 * A lithium cell takes less and less current as it fills, and many phones stop at a charge limit,
 * so a slow reading then says nothing about the port.
 */
internal fun chargeHoldReason(isCharging: Boolean, isFull: Boolean, levelPercent: Int): String? = when {
    isFull || levelPercent >= NEARLY_FULL_PERCENT ->
        "The battery is at $levelPercent%, and phones slow down their charging when nearly full. " +
            "Test again below $NEARLY_FULL_PERCENT%."

    !isCharging ->
        "Plugged in, but the phone is not charging right now. Check the charger, the cable and any " +
            "charge limit in the battery settings, then test again."

    else -> null
}

/**
 * Converts one run's `BATTERY_PROPERTY_CURRENT_NOW` readings to milliamps.
 *
 * The property is documented as microamps, but many OEM kernels report milliamps, and the sign for
 * "charging" varies too. The unit is decided once for the whole run, because a small microamp
 * reading on its own looks like thousands of milliamps. Returns null when it could be either.
 */
internal fun toMilliamps(readings: List<Int>): List<Double>? {
    val magnitudes = readings.map { abs(it.toDouble()) }
    val largest = magnitudes.maxOrNull() ?: return null
    return when {
        largest > SURELY_MICROAMPS -> magnitudes.map { it / 1000.0 }
        largest > LARGEST_PLAUSIBLE_MILLIAMPS -> null
        else -> magnitudes
    }
}

private const val NEARLY_FULL_PERCENT = 80
private const val SURELY_MICROAMPS = 20_000.0
private const val LARGEST_PLAUSIBLE_MILLIAMPS = 10_000.0
