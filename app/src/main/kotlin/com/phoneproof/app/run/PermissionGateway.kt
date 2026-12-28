package com.phoneproof.app.run

import android.Manifest
import com.phoneproof.diagnostics.model.PermissionGate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A permission question waiting for the person holding the phone. */
data class PermissionRequest(
    val permissions: List<String>,
    /** Plain name for what is being asked for, such as "phone access". */
    val accessName: String,
    val reason: String?,
    val isSystemDialogOpen: Boolean = false,
)

/**
 * The runner's [PermissionGate], answered by the screen.
 *
 * It holds the question, not the Activity, so a rotation in the middle of one loses nothing. The
 * answer is always read back from Android: a dialog that was dismissed, or that granted only
 * approximate location, counts as a refusal. Each question is asked at most once per run, because
 * several checks can want the same permission.
 */
class PermissionGateway(private val isGrantedNow: (String) -> Boolean) : PermissionGate {

    private val _pending = MutableStateFlow<PermissionRequest?>(null)
    val pending: StateFlow<PermissionRequest?> = _pending.asStateFlow()

    private var answer: CompletableDeferred<Boolean>? = null
    private val refusedThisRun = mutableSetOf<String>()

    fun onRunStarted() = refusedThisRun.clear()

    override fun isGranted(permission: String): Boolean = isGrantedNow(permission)

    override suspend fun request(permission: String, rationale: String?): Boolean {
        if (permission in refusedThisRun) return false
        val waiting = CompletableDeferred<Boolean>()
        answer = waiting
        _pending.value = PermissionRequest(
            permissions = listOf(permission) + COMPANIONS[permission].orEmpty(),
            accessName = accessNameFor(permission),
            reason = rationale,
        )
        return try {
            val isAllowed = waiting.await() && isGrantedNow(permission)
            if (!isAllowed) refusedThisRun += permission
            isAllowed
        } finally {
            _pending.value = null
            answer = null
        }
    }

    /** False when there is nothing to ask, or Android's dialog is already on its way. */
    fun onSystemDialogOpened(): Boolean {
        val request = _pending.value?.takeUnless { it.isSystemDialogOpen } ?: return false
        _pending.value = request.copy(isSystemDialogOpen = true)
        return true
    }

    fun onSystemDialogClosed() {
        answer?.complete(true)
    }

    fun decline() {
        answer?.complete(false)
    }

    companion object {
        /** Permissions Android expects, or the check needs, in the same dialog. */
        private val COMPANIONS = mapOf(
            Manifest.permission.ACCESS_FINE_LOCATION to listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
        )

        fun accessNameFor(permission: String): String = when (permission) {
            Manifest.permission.READ_PHONE_STATE -> "phone access"
            Manifest.permission.ACCESS_FINE_LOCATION -> "location"
            Manifest.permission.BLUETOOTH_CONNECT -> "nearby devices"
            else -> permission.substringAfterLast('.').lowercase().replace('_', ' ')
        }
    }
}
