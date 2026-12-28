package com.phoneproof.report.security

import java.util.Locale
import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.Display
import java.security.MessageDigest

/**
 * Derives a stable identifier for a phone's model and configuration, not for one unit.
 *
 * It catches a report from a different kind of phone. It cannot catch a report from another unit of
 * the same model with the same RAM and storage, because both produce the same hardware id. Only
 * attributes that survive a reboot and a factory reset are used, and nothing personally identifying
 * goes in: no IMEI, no serial, no advertising ID.
 */
object DeviceFingerprint {

    /** Recomputable at verification time on any phone of the same model and configuration. */
    fun hardwareId(context: Context): String {
        val attributes = listOf(
            Build.MANUFACTURER,
            Build.BRAND,
            Build.MODEL,
            Build.DEVICE,
            Build.BOARD,
            Build.HARDWARE,
            Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            socModel(),
            screenSignature(context),
            roundedRamGb(context).toString(),
            roundedStorageGb().toString(),
        )
        return sha256(attributes.joinToString("|"))
    }

    /**
     * Per-report value: the hardware id mixed with the time of issue, so two reports from the same
     * phone do not share a fingerprint. The PDF prints its first 16 characters.
     */
    fun reportFingerprint(context: Context, generatedAtEpochMs: Long): String =
        sha256("${hardwareId(context)}|$generatedAtEpochMs")

    /** Recomputes the fingerprint for a report being checked on the current phone. */
    fun matches(context: Context, storedFingerprint: String, generatedAtEpochMs: Long): Boolean =
        reportFingerprint(context, generatedAtEpochMs)
            .equals(storedFingerprint, ignoreCase = true)

    /**
     * The panel's largest mode with its sides in a fixed order, so neither rotating the phone nor
     * changing its resolution or display size setting turns it into a "different phone".
     */
    internal fun screenSignature(sizes: List<Pair<Int, Int>>): String {
        val (width, height) = sizes.maxByOrNull { it.first.toLong() * it.second } ?: return "unknown"
        return "${minOf(width, height)}x${maxOf(width, height)}"
    }

    private fun socModel(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else ""

    private fun screenSignature(context: Context): String = runCatching {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val modes = displayManager.getDisplay(Display.DEFAULT_DISPLAY).supportedModes
        screenSignature(modes.map { it.physicalWidth to it.physicalHeight })
    }.getOrDefault("unknown")

    /** Rounded so a few reserved megabytes cannot change the identity between runs. */
    private fun roundedRamGb(context: Context): Int = runCatching {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        Math.round(info.totalMem / 1_000_000_000.0).toInt()
    }.getOrDefault(0)

    private fun roundedStorageGb(): Int = runCatching {
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        Math.round(stat.blockCountLong * stat.blockSizeLong / 1_000_000_000.0).toInt()
    }.getOrDefault(0)

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(Locale.US, it) }
}
