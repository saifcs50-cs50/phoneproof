package com.phoneproof.app.run

import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Keeps the last finished run on disk, so its results are still there after Android ends the app,
 * as it does when a one-time permission runs out in the background.
 */
class RunStore(private val file: File, private val onError: (Exception) -> Unit = {}) {

    private val json = Json { allowSpecialFloatingPointValues = true }

    fun save(completed: CompletedRun) {
        clear()
        try {
            file.parentFile?.mkdirs()
            val temp = File(file.path + ".tmp")
            temp.writeText(json.encodeToString(CompletedRun.serializer(), completed))
            if (!temp.renameTo(file)) throw IOException("Could not keep the finished run")
        } catch (error: IOException) {
            onError(error)
        }
    }

    /** Null when there is none, or when it cannot be read back, for example after an app update. */
    fun load(): CompletedRun? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString(CompletedRun.serializer(), file.readText())
        } catch (error: IOException) {
            onError(error)
            null
        } catch (error: IllegalArgumentException) {
            // SerializationException, and the checks results make on construction.
            onError(error)
            null
        }
    }

    fun clear() {
        file.delete()
    }
}
