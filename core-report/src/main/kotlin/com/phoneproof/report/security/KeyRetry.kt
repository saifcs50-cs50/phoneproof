package com.phoneproof.report.security

import java.security.InvalidKeyException
import java.security.UnrecoverableKeyException

/**
 * Runs [block], and if the stored key cannot be loaded or used, discards it and runs [block] once
 * more. Reports carry their own public key, so those signed with the old key still verify.
 */
internal fun <T> retryingWithFreshKey(discardKey: () -> Unit, block: () -> T): T =
    try {
        block()
    } catch (_: UnrecoverableKeyException) {
        discardKey()
        block()
    } catch (_: InvalidKeyException) {
        discardKey()
        block()
    }
