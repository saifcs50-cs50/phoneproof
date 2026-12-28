package com.phoneproof.diagnostics.tests.auto

import com.phoneproof.diagnostics.model.Finding
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.model.TestResult

/** What the battery's own readings say, whether or not its capacity could be worked out. */
internal fun batteryConditionFindings(
    cycleCount: Int?,
    temperatureC: Double?,
    osHealthLabel: String,
): List<Finding> = buildList {
    if (cycleCount != null && cycleCount > HIGH_CYCLE_COUNT) {
        add(
            Finding(
                Severity.MINOR,
                "$cycleCount charge cycles recorded: heavy use for a second-hand handset.",
                BatteryHealthTest.KEY_CYCLES,
            ),
        )
    }

    if (temperatureC != null && temperatureC > HOT_IDLE_TEMP_C) {
        add(
            Finding(
                Severity.MINOR,
                "Battery is ${temperatureC.toInt()} °C before any load: check for a swollen " +
                    "cell or a background process cooking the phone.",
                BatteryHealthTest.KEY_TEMPERATURE,
            ),
        )
    }

    if (osHealthLabel != "Good" && osHealthLabel != "Unknown") {
        add(
            Finding(
                Severity.MAJOR,
                "The operating system reports battery health as '$osHealthLabel'.",
                BatteryHealthTest.KEY_OS_HEALTH,
            ),
        )
    }
}

/** The result when no capacity figure exists: bad readings are still reported, and good ones prove nothing. */
internal fun batteryWithoutCapacity(
    measurements: List<Measurement>,
    findings: List<Finding>,
    reason: String,
): TestResult {
    val summary = "Capacity not measurable, but another battery reading is a concern"
    return when {
        findings.any { it.severity >= Severity.MAJOR } -> TestResult.Fail(summary, measurements, findings)
        findings.isNotEmpty() -> TestResult.Warn(summary, measurements, findings)
        else -> TestResult.Unsupported("Battery capacity could not be worked out. $reason")
    }
}

private const val HIGH_CYCLE_COUNT = 500
private const val HOT_IDLE_TEMP_C = 40.0
