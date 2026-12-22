package com.phoneproof.diagnostics.runner

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Runs [block] for at most [limitMs], or returns null. The clock stands still while [isPaused] is
 * true, so a check doesn't time out because someone is reading a permission question.
 */
internal suspend fun <T : Any> withPausableTimeout(
    limitMs: Long,
    isPaused: StateFlow<Boolean>,
    block: suspend () -> T,
): T? = coroutineScope {
    val work = async { block() }
    val clock = launch {
        var remainingMs = limitMs
        while (remainingMs > 0) {
            isPaused.first { !it }
            delay(TICK_MS)
            remainingMs -= TICK_MS
        }
        work.cancel()
    }
    try {
        work.await()
    } catch (_: CancellationException) {
        ensureActive() // cancelled from outside: pass it on
        null
    } finally {
        clock.cancel()
    }
}

private const val TICK_MS = 100L
