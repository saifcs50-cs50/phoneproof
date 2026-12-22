package com.phoneproof.diagnostics.tests.auto

import com.phoneproof.diagnostics.model.Finding
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.MeasurementConfidence
import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.model.TestResult
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** The dates a phone will share with an app. Any of them can be missing. */
internal data class AgeSignals(
    val nowEpochMs: Long,
    val firmwareBuiltEpochMs: Long?,
    val securityPatchEpochMs: Long?,
    val firstAppInstallEpochMs: Long?,
    val launchYear: Int?,
    val isLaunchYearVerified: Boolean = false,
)

/**
 * Turns [AgeSignals] into bounds on the phone's age.
 *
 * Only two of the dates say anything about age:
 *  - the oldest app install: the phone was already in use then, so it is a lower bound. A factory
 *    reset wipes it, so the real age can be higher;
 *  - the model's launch year: no unit is older than its model, so it is an upper bound.
 *
 * The firmware build date and security patch level move forward with every update. An old phone
 * updated last week shows last week's dates, so they are reported but never used as an age.
 */
internal fun deviceAgeResult(signals: AgeSignals): TestResult {
    val now = signals.nowEpochMs
    val patch = signals.securityPatchEpochMs?.takeIf { it in MIN_PLAUSIBLE_EPOCH..now }
    val firmware = signals.firmwareBuiltEpochMs?.takeIf { it in MIN_PLAUSIBLE_EPOCH..now }
    val launch = signals.launchYear?.let(::yearStart)?.takeIf { it in MIN_PLAUSIBLE_EPOCH..now }
    // An install older than the model itself comes from a clock that was wrong at the time.
    val firstInstall = signals.firstAppInstallEpochMs
        ?.takeIf { it in (launch ?: MIN_PLAUSIBLE_EPOCH)..now }

    val minMonths = firstInstall?.let { wholeMonths(now - it) }?.takeIf { it >= 1 }
    val maxMonths = launch?.let { wholeMonths(now - it) + 1 }

    if (minMonths == null && maxMonths == null) {
        return TestResult.Unsupported(cannotTell(hasRecentInstall = firstInstall != null, patch))
    }

    val measurements = buildList {
        minMonths?.let {
            add(Measurement.count(DeviceAgeTest.KEY_MIN_MONTHS, "In use for at least", it, unit = "months"))
            add(
                Measurement.text(
                    DeviceAgeTest.KEY_FIRST_INSTALL,
                    "Oldest app install",
                    formatMonth(firstInstall),
                    note = "a factory reset wipes earlier dates, so the phone can be older than this",
                ),
            )
        }
        maxMonths?.let {
            val confidence =
                if (signals.isLaunchYearVerified) MeasurementConfidence.HIGH else MeasurementConfidence.LOW
            add(Measurement.count(DeviceAgeTest.KEY_MAX_MONTHS, "No older than", it, unit = "months").withConfidence(confidence))
            add(
                Measurement.text(
                    DeviceAgeTest.KEY_LAUNCH_YEAR,
                    "Model launch year",
                    signals.launchYear.toString(),
                    note = "no unit is older than its model",
                ).withConfidence(confidence),
            )
        }
        patch?.let {
            add(Measurement.text(DeviceAgeTest.KEY_PATCH, "Security patch level", formatMonth(it), note = UPDATE_NOTE))
        }
        firmware?.let {
            add(Measurement.text(DeviceAgeTest.KEY_FIRMWARE, "Firmware build date", formatMonth(it), note = UPDATE_NOTE))
        }
    }

    return TestResult.Pass(summary(minMonths, maxMonths, signals.launchYear), measurements, findings(minMonths))
}

private fun summary(minMonths: Long?, maxMonths: Long?, launchYear: Int?): String = when {
    minMonths != null && maxMonths != null ->
        "In use for at least ${spell(minMonths)}, and no older than ${spell(maxMonths)}"
    minMonths != null -> "In use for at least ${spell(minMonths)}"
    else -> "No older than ${spell(maxMonths!!)}, because this model came out in $launchYear"
}

private fun findings(minMonths: Long?): List<Finding> = buildList {
    add(
        Finding(
            Severity.INFO,
            "These are limits, not a manufacturing date. Android doesn't give apps one, and a factory " +
                "reset can make a phone look newer than it is.",
        ),
    )
    if (minMonths != null && minMonths > LONG_SERVICE_MONTHS) {
        add(
            Finding(
                Severity.MINOR,
                "The phone has been in use for at least ${minMonths / 12} years. Expect battery wear, and " +
                    "check whether it still gets security updates.",
                DeviceAgeTest.KEY_MIN_MONTHS,
            ),
        )
    }
}

private fun cannotTell(hasRecentInstall: Boolean, patch: Long?): String = when {
    hasRecentInstall ->
        "Can't tell. The oldest app was installed in the last month, so the phone is either new or was " +
            "recently reset."
    patch != null ->
        "Can't tell. Android doesn't tell apps when a phone was made, and the date it does share " +
            "(security patch ${formatMonth(patch)}) only shows the last software update."
    else -> "Can't tell. Android doesn't tell apps when a phone was made."
}

private fun spell(months: Long): String {
    val years = months / 12
    val rest = months % 12
    return when {
        months < 24 -> if (months == 1L) "1 month" else "$months months"
        rest == 0L -> "$years years"
        rest == 1L -> "$years years 1 month"
        else -> "$years years $rest months"
    }
}

private fun yearStart(year: Int): Long =
    LocalDate.of(year, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun wholeMonths(durationMs: Long): Long =
    (TimeUnit.MILLISECONDS.toDays(durationMs) / AVERAGE_DAYS_PER_MONTH).toLong()

private fun formatMonth(epochMs: Long): String =
    SimpleDateFormat("MMM yyyy", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(epochMs))

private const val UPDATE_NOTE = "changes with every update, so it says nothing about age"

/** 2010-01-01; anything earlier is a broken clock. */
private const val MIN_PLAUSIBLE_EPOCH = 1_262_304_000_000L
private const val AVERAGE_DAYS_PER_MONTH = 30.44
private const val LONG_SERVICE_MONTHS = 48
