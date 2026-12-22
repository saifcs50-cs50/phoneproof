package com.phoneproof.diagnostics.tests.auto

import android.content.pm.ApplicationInfo
import android.os.Build
import com.phoneproof.diagnostics.catalog.DeviceSpecCatalog
import com.phoneproof.diagnostics.model.Category
import com.phoneproof.diagnostics.model.DiagnosticTest
import com.phoneproof.diagnostics.model.TestContext
import com.phoneproof.diagnostics.model.TestResult
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Reports what can be said about the phone's age: a lower bound, an upper bound, both, or that it
 * can't tell. The reasoning is in [deviceAgeResult], which has no Android types and is unit-tested.
 */
class DeviceAgeTest : DiagnosticTest {

    override val id = ID
    override val title = "Device age"
    override val category = Category.IDENTITY
    override val estimatedDurationMs = 900L

    override suspend fun run(ctx: TestContext): TestResult {
        ctx.progress.update(0.2f, "Reading update dates")
        val patch = parsePatchDate()

        ctx.progress.update(0.5f, "Reading the oldest app install")
        val firstInstall = earliestUserInstall(ctx)
        val spec = DeviceSpecCatalog.get(ctx.app).forCurrentDevice()

        ctx.progress.update(1f, "Age checked")
        return deviceAgeResult(
            AgeSignals(
                nowEpochMs = System.currentTimeMillis(),
                firmwareBuiltEpochMs = Build.TIME,
                securityPatchEpochMs = patch,
                firstAppInstallEpochMs = firstInstall,
                launchYear = spec?.launchYear,
                isLaunchYearVerified = spec?.verified == true,
            ),
        )
    }

    private fun parsePatchDate(): Long? {
        val patch = Build.VERSION.SECURITY_PATCH?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .parse(patch)?.time
        }.getOrNull()
    }

    /**
     * The earliest `firstInstallTime` among apps the user added. PhoneProof itself is left out: it
     * was installed to run this check, so its date says nothing about the phone.
     *
     * Android 11 and later hide most other apps from this list, so it is often empty there.
     */
    private fun earliestUserInstall(ctx: TestContext): Long? = runCatching {
        val systemFlags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        ctx.app.packageManager.getInstalledPackages(0)
            .filter { it.packageName != ctx.app.packageName }
            .filter { (it.applicationInfo?.flags ?: 0) and systemFlags == 0 }
            .minOfOrNull { it.firstInstallTime }
    }.getOrNull()

    companion object {
        const val ID = "identity.age_estimate"

        const val KEY_MIN_MONTHS = "age.min_months"
        const val KEY_MAX_MONTHS = "age.max_months"
        const val KEY_FIRST_INSTALL = "age.first_app_installed"
        const val KEY_LAUNCH_YEAR = "age.model_launch_year"
        const val KEY_PATCH = "age.security_patch_level"
        const val KEY_FIRMWARE = "age.firmware_build_date"
    }
}
