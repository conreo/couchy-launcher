package com.conreo.couchytv.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal object RemoteCompanion {
    const val PACKAGE = "com.conreo.couchytv.remote"
    private const val MIN_API_VERSION = 1L
    const val FIRE_HOME_VERSION = 3L
    private const val LOCAL_TEST_APK = "couchy-companion-test.apk"
    private const val RELEASE = "https://github.com/dikodahan/couchy-launcher/releases/tag/remote-buttons-v1.0.2"
    val download = RecommendedApp(
        "Couchy Launcher", "Couchy remote buttons",
        "https://github.com/dikodahan/couchy-launcher/releases/download/remote-buttons-v1.0.2/Couchy-Remote-Buttons.apk",
    )
    fun downloads(context: Context) = RecommendedApps(context, RELEASE)

    fun hasLocalTestApk(context: Context): Boolean =
        context.assets.list("")?.contains(LOCAL_TEST_APK) == true

    val ACCESSIBILITY_COMPONENT = ComponentName(PACKAGE, "$PACKAGE.RemoteAccessibilityService")

    fun settingsIntent(action: String) = Intent("$PACKAGE.$action").setClassName(PACKAGE, "$PACKAGE.RemoteApiActivity")

    fun isInstalled(context: Context): Boolean = installedPackage(context) != null

    @Suppress("DEPRECATION")
    fun installedPackage(context: Context): PackageInfo? = try {
        val pm = context.packageManager
        pm.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES).takeIf {
            it.longVersionCode >= MIN_API_VERSION &&
                pm.checkSignatures(context.packageName, PACKAGE) == PackageManager.SIGNATURE_MATCH
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    @Suppress("DEPRECATION")
    suspend fun installer(
        context: Context,
        downloads: RecommendedApps,
        minimumVersion: Long,
        localTestApk: Boolean,
    ): Intent = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "remote-companion-install")
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Missing companion APK cache")
        val candidate = File.createTempFile("companion-", ".apk", context.cacheDir)
        val apk = File(directory, "Couchy-Remote-Buttons.apk")
        val job = currentCoroutineContext()
        try {
            val source = if (localTestApk) context.assets.open(LOCAL_TEST_APK)
                else ParcelFileDescriptor.AutoCloseInputStream(downloads.openCompletedApk(download))
            source.use { input ->
                candidate.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var remaining = 8 * 1024 * 1024
                    while (true) {
                        job.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        remaining -= count
                        if (remaining < 0) throw IOException("Companion APK too large")
                        output.write(buffer, 0, count)
                    }
                }
            }
            val pm = context.packageManager
            val archive = pm.getPackageArchiveInfo(candidate.path, PackageManager.GET_SIGNING_CERTIFICATES)
            val launcherSigners = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signerDigests()
            if (archive?.packageName != PACKAGE || archive.longVersionCode < minimumVersion ||
                launcherSigners.isEmpty() || archive.signerDigests() != launcherSigners
            ) throw IOException("Unverified Couchy companion APK")
            job.ensureActive()
            if (!candidate.renameTo(apk)) throw IOException("Could not save companion APK")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
            Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (error: IOException) {
            try {
                downloads.delete(download)
            } catch (cleanup: IOException) {
                error.addSuppressed(cleanup)
            }
            throw error
        } finally {
            candidate.delete()
        }
    }
}

internal fun PackageInfo.signerDigests(): Set<String> =
    signingInfo?.apkContentsSigners.orEmpty().map { cert ->
        MessageDigest.getInstance("SHA-256").digest(cert.toByteArray()).joinToString("") { "%02x".format(it) }
    }.toSet()
