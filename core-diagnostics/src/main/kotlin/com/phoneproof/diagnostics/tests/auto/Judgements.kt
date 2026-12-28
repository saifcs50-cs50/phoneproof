package com.phoneproof.diagnostics.tests.auto

import java.time.LocalDate

// Pure judgements pulled out of the tests so they can run on the JVM.

/**
 * Speed tier from the fsync'd write alone. The read figure can come from RAM, so it never lifts a
 * slow phone into a faster tier.
 */
fun classifyStorage(writeMbps: Double): String = when {
    writeMbps > 300 -> "Fast storage"
    writeMbps > 150 -> "Mid-range storage"
    writeMbps > 60 -> "Entry-level storage"
    else -> "Slow storage"
}

/** How old a security patch is, or null when the date is unreadable or lies in the future. */
fun patchAgeNote(patch: String, today: LocalDate): String? {
    val date = runCatching { LocalDate.parse(patch) }.getOrNull() ?: return null
    if (date.isAfter(today)) return null
    val months = java.time.temporal.ChronoUnit.MONTHS.between(date, today)
    return when {
        !date.plusMonths(6).isBefore(today) -> "Current: patched within the last 6 months"
        !date.plusMonths(18).isBefore(today) -> "$months months old"
        else -> "$months months old: check whether this model still gets updates"
    }
}

enum class LockState { LOCKED, UNLOCKED, UNKNOWN }

/** Any property that says unlocked wins over one that says locked. */
fun lockStateOf(flashLocked: String?, vbmetaState: String?, verified: String?): LockState = when {
    flashLocked == "0" || vbmetaState.equals("unlocked", true) -> LockState.UNLOCKED
    flashLocked == "1" || vbmetaState.equals("locked", true) -> LockState.LOCKED
    verified == null -> LockState.UNKNOWN
    verified.equals("green", true) -> LockState.LOCKED
    else -> LockState.UNLOCKED
}
