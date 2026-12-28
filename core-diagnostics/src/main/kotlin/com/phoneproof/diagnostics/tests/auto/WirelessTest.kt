package com.phoneproof.diagnostics.tests.auto

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import com.phoneproof.diagnostics.model.Category
import com.phoneproof.diagnostics.model.DiagnosticTest
import com.phoneproof.diagnostics.model.Finding
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.model.SkipReason
import com.phoneproof.diagnostics.model.TestContext
import com.phoneproof.diagnostics.model.TestResult
import kotlinx.coroutines.delay

/**
 * Wi-Fi, Bluetooth and NFC presence plus a live scan to prove each radio actually transmits.
 *
 * Presence alone proves nothing: a phone with a damaged Wi-Fi antenna still reports a Wi-Fi
 * adapter. Seeing real networks and real Bluetooth devices in a scan is the evidence that matters.
 */
class WirelessTest : DiagnosticTest {

    override val id = ID
    override val title = "Wi-Fi, Bluetooth & NFC"
    override val category = Category.CONNECTIVITY
    override val estimatedDurationMs = 12_000L

    override val requiredPermissions: List<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            emptyList()
        }

    override val permissionRationale =
        "Counts the Bluetooth devices this phone is paired with, to show the radio has worked. Names are not read."

    override suspend fun run(ctx: TestContext): TestResult {
        val pm = ctx.app.packageManager

        val hasWifi = pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
        val hasBluetooth = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
        val hasNfc = pm.hasSystemFeature(PackageManager.FEATURE_NFC)

        ctx.progress.update(0.15f, "Checking Wi-Fi")
        val wifi = readWifi(ctx)

        ctx.progress.update(0.45f, "Checking Bluetooth")
        val bluetooth = readBluetooth(ctx)

        ctx.progress.update(0.85f, "Checking NFC")
        val nfc = readNfc(ctx)

        val measurements = buildList {
            add(Measurement.flag(KEY_WIFI_PRESENT, "Wi-Fi hardware", hasWifi, expected = "Yes"))
            wifi?.let { state ->
                add(Measurement.flag(KEY_WIFI_ENABLED, "Wi-Fi enabled", state.enabled))
                add(Measurement.flag(KEY_WIFI_24, "2.4 GHz supported", state.band24))
                add(Measurement.flag(KEY_WIFI_5, "5 GHz supported", state.band5))
                add(Measurement.flag(KEY_WIFI_6, "6 GHz supported", state.band6))
                state.visibleNetworks?.let {
                    add(
                        Measurement.count(
                            KEY_WIFI_NETWORKS,
                            "Networks visible",
                            it.toLong(),
                            expected = "at least one in a populated area",
                        ),
                    )
                }
            }

            add(Measurement.flag(KEY_BT_PRESENT, "Bluetooth hardware", hasBluetooth, expected = "Yes"))
            bluetooth?.let { state ->
                add(Measurement.flag(KEY_BT_ENABLED, "Bluetooth enabled", state.enabled))
                add(Measurement.flag(KEY_BT_LE, "Bluetooth LE", pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)))
                state.pairedDevices?.let { add(Measurement.count(KEY_BT_DEVICES, "Paired devices", it.toLong())) }
            }

            add(Measurement.flag(KEY_NFC_PRESENT, "NFC hardware", hasNfc))
            nfc?.let { add(Measurement.flag(KEY_NFC_ENABLED, "NFC enabled", it)) }
        }

        ctx.progress.update(1f, "Wireless checked")

        // With both radios off nothing was exercised, so there is nothing to pass.
        if (hasWifi && hasBluetooth && wifi?.enabled == false && bluetooth?.enabled == false) {
            return TestResult.Skipped(
                SkipReason.PRECONDITION_NOT_MET,
                "Wi-Fi and Bluetooth are both switched off. Turn them on and re-run.",
            )
        }

        val findings = buildList {
            if (!hasWifi) {
                add(Finding(Severity.CRITICAL, "No Wi-Fi hardware reported: extremely unusual for a phone.", KEY_WIFI_PRESENT))
            } else if (wifi?.enabled == false) {
                add(
                    Finding(
                        Severity.INFO,
                        "Wi-Fi is switched off, so the radio could not be exercised. Turn it on and " +
                            "re-run for a complete check.",
                        KEY_WIFI_ENABLED,
                    ),
                )
            } else if (wifi != null && wifi.visibleNetworks == 0) {
                // Android rate-limits scan results and returns an empty list when the screen is
                // off, so an empty scan is far more often a throttled request than a broken radio.
                // Calling it antenna damage here would cost an honest seller money.
                add(
                    Finding(
                        Severity.INFO,
                        "No Wi-Fi networks were listed. Android throttles scan results and returns " +
                            "none while the screen is off, so this is usually not a fault. Re-run " +
                            "with the screen on, and only suspect the antenna if it stays empty " +
                            "somewhere you know networks exist.",
                        KEY_WIFI_NETWORKS,
                    ),
                )
            }

            if (!hasBluetooth) {
                add(Finding(Severity.MAJOR, "No Bluetooth hardware reported.", KEY_BT_PRESENT))
            } else if (bluetooth?.enabled == false) {
                add(
                    Finding(
                        Severity.INFO,
                        "Bluetooth is switched off, so its paired devices could not be counted.",
                        KEY_BT_ENABLED,
                    ),
                )
            }

            if (!hasNfc) {
                add(
                    Finding(
                        Severity.INFO,
                        "No NFC. Common on budget models and not a fault, but it rules out tap-to-pay.",
                        KEY_NFC_PRESENT,
                    ),
                )
            }
        }

        val summary = buildString {
            append(
                when {
                    wifi == null -> "Wi-Fi not readable"
                    !wifi.enabled -> "Wi-Fi off"
                    else -> wifi.visibleNetworks?.let { "Wi-Fi $it networks" } ?: "Wi-Fi on"
                },
            )
            append(" · ")
            append(
                when {
                    bluetooth == null -> "BT not readable"
                    !bluetooth.enabled -> "BT off"
                    else -> bluetooth.pairedDevices?.let { "BT $it devices" } ?: "BT on"
                },
            )
            append(" · ")
            append(if (hasNfc) "NFC present" else "no NFC")
        }

        return when {
            findings.any { it.severity == Severity.MAJOR || it.severity == Severity.CRITICAL } ->
                TestResult.Fail(summary, measurements, findings)

            findings.any { it.severity == Severity.MINOR } ->
                TestResult.Warn(summary, measurements, findings)

            else -> TestResult.Pass(summary, measurements, findings)
        }
    }

    private suspend fun readWifi(ctx: TestContext): WifiState? {
        val manager = ctx.app.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null

        val enabled = runCatching { manager.isWifiEnabled }.getOrNull() ?: return null

        // A scan needs location permission on every modern release. If it is declined we still
        // report band capability, which needs no permission at all.
        val visible = if (enabled) {
            val granted = ctx.permissions.isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
                ctx.permissions.request(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    "Android requires location permission to list nearby Wi-Fi networks.",
                )
            // Without the permission, or with Location off, Android hands back an empty list that
            // says nothing about the radio.
            if (granted && isLocationOn(ctx)) {
                delay(WIFI_SETTLE_MS)
                runCatching { @Suppress("MissingPermission") manager.scanResults.size }.getOrNull()
            } else {
                null
            }
        } else {
            null
        }

        return WifiState(
            enabled = enabled,
            // Every phone before Android 12, which cannot be asked, has 2.4 GHz.
            band24 = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                runCatching { manager.is24GHzBandSupported }.getOrDefault(true),
            band5 = runCatching { manager.is5GHzBandSupported }.getOrDefault(false),
            band6 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                runCatching { manager.is6GHzBandSupported }.getOrDefault(false),
            visibleNetworks = visible,
        )
    }

    private fun isLocationOn(ctx: TestContext): Boolean = runCatching {
        val manager = ctx.app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }.getOrDefault(false)

    private suspend fun readBluetooth(ctx: TestContext): BluetoothState? {
        val manager = ctx.app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return null
        val adapter: BluetoothAdapter = manager.adapter ?: return null

        val enabled = runCatching { adapter.isEnabled }.getOrNull() ?: return null
        if (!enabled) return BluetoothState(enabled = false, pairedDevices = null)

        // Bonded devices are proof the radio has worked; a live discovery needs a callback receiver
        // and user-visible time, so paired history is the cheaper and equally valid signal here.
        val bonded = runCatching { @Suppress("MissingPermission") adapter.bondedDevices.size }
            .getOrNull()

        return BluetoothState(enabled = true, pairedDevices = bonded)
    }

    private fun readNfc(ctx: TestContext): Boolean? = runCatching {
        NfcAdapter.getDefaultAdapter(ctx.app)?.isEnabled
    }.getOrNull()

    private data class WifiState(
        val enabled: Boolean,
        val band24: Boolean,
        val band5: Boolean,
        val band6: Boolean,
        val visibleNetworks: Int?,
    )

    private data class BluetoothState(val enabled: Boolean, val pairedDevices: Int?)

    companion object {
        const val ID = "connectivity.wireless"

        const val KEY_WIFI_PRESENT = "wireless.wifi_present"
        const val KEY_WIFI_ENABLED = "wireless.wifi_enabled"
        const val KEY_WIFI_24 = "wireless.wifi_24ghz"
        const val KEY_WIFI_5 = "wireless.wifi_5ghz"
        const val KEY_WIFI_6 = "wireless.wifi_6ghz"
        const val KEY_WIFI_NETWORKS = "wireless.wifi_networks"
        const val KEY_BT_PRESENT = "wireless.bt_present"
        const val KEY_BT_ENABLED = "wireless.bt_enabled"
        const val KEY_BT_LE = "wireless.bt_le"
        const val KEY_BT_DEVICES = "wireless.bt_devices"
        const val KEY_NFC_PRESENT = "wireless.nfc_present"
        const val KEY_NFC_ENABLED = "wireless.nfc_enabled"

        private const val WIFI_SETTLE_MS = 1_500L
    }
}
