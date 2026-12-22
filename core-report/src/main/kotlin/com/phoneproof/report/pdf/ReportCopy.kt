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
