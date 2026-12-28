package com.phoneproof.diagnostics.util

import android.app.ActivityManager

/**
 * True when this process owns a visible window.
 *
 * Android slows, throttles or freezes an app that is off screen, so a timing taken there says
 * nothing about the hardware.
 */
internal fun isAppInForeground(): Boolean = runCatching {
    val state = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(state)
    state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
}.getOrDefault(false)
