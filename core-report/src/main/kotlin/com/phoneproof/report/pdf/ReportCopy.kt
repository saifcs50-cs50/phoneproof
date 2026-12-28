package com.phoneproof.report.pdf

import com.phoneproof.diagnostics.model.MeasurementConfidence
import com.phoneproof.diagnostics.model.TestResult

private const val BATTERY_HEALTH_KEY = "battery.health_pct"

internal fun customerLine(name: String, phone: String): String =
    "Customer: " + listOf(name, phone).filter { it.isNotBlank() }.joinToString(" · ")

/** True when the battery figure in [result] is too weak to colour as a warning. */
internal fun isBatteryEstimate(result: TestResult): Boolean =
    (result as? TestResult.Executed)?.measurements.orEmpty().any {
        it.key == BATTERY_HEALTH_KEY && it.confidence == MeasurementConfidence.LOW
    }

private const val PAIR_GAP = 8f

/** True when a label and its right-aligned value fit on one line without touching. */
internal fun fitsBeside(labelWidth: Float, valueWidth: Float, rowWidth: Float): Boolean =
    labelWidth + PAIR_GAP + valueWidth <= rowWidth

/** Points come off the category's own 100, not off the score out of 100. */
internal fun deductionHeading(points: Double, category: String): String =
    "−${Math.round(points)} of 100 in $category"
