package com.conreo.couchytv.data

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

internal object FireHome {
    const val PACKAGE = "io.github.toolicious.homeonfire"
    const val RELEASES = "https://github.com/toolicious/home-on-fire/releases/latest"
    private const val PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"
    const val GRANT_COMMAND = "pm grant --user current $PACKAGE $PERMISSION"
    val companion = RecommendedApp("Fire TV", "Home on Fire", "$RELEASES/download/home-on-fire.apk")

    // SHA-256 of the signing certificate on the publisher's official APK.
    private val certificate = "ed50072a63376ba7c7f6ffc6dc566c569044d9982d5b3fa97fe534cd96610d4f"
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    fun isOfficial(context: Context): Boolean {
        // Fire OS can throw from hasSigningCertificate when the package is missing.
        val installed = try {
            context.packageManager.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (_: PackageManager.NameNotFoundException) {
            return false
        }
        return isOfficialPackage(installed)
    }

    private fun isOfficialPackage(info: PackageInfo): Boolean {
        if (info.packageName != PACKAGE) return false
        val signingInfo = info.signingInfo ?: return false
        if (signingInfo.hasMultipleSigners()) return false
        val digest = MessageDigest.getInstance("SHA-256")
        return signingInfo.signingCertificateHistory.orEmpty().any {
            MessageDigest.isEqual(certificate, digest.digest(it.toByteArray()))
        }
    }

    @Suppress("DEPRECATION")
    suspend fun installer(context: Context, downloads: RecommendedApps): Intent = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "fire-home-install")
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Missing APK cache")
        val candidate = File.createTempFile("fire-home-", ".apk", context.cacheDir)
        val apk = File(directory, "home-on-fire.apk")
        val job = currentCoroutineContext()
        try {
            ParcelFileDescriptor.AutoCloseInputStream(downloads.openCompletedApk(companion)).use { input ->
                candidate.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var remaining = 64L * 1024 * 1024
                    while (true) {
                        job.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        remaining -= count
                        if (remaining < 0) throw IOException("Home on Fire APK too large")
                        output.write(buffer, 0, count)
                    }
                }
            }
            val info = context.packageManager.getPackageArchiveInfo(
                candidate.path, PackageManager.GET_SIGNING_CERTIFICATES,
            )
            if (info == null || !isOfficialPackage(info)) throw IOException("Unverified Home on Fire APK")
            job.ensureActive()
            if (!candidate.renameTo(apk)) throw IOException("Could not save verified Home on Fire APK")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
            Intent(Intent.ACTION_INSTALL_PACKAGE)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (error: IOException) {
            // Let the next attempt download a new copy after a failed verification.
            try {
                downloads.delete(companion)
            } catch (cleanupError: IOException) {
                error.addSuppressed(cleanupError)
            }
            throw error
        } finally {
            candidate.delete()
        }
    }

    fun hasGrant(context: Context): Boolean =
        context.packageManager.checkPermission(PERMISSION, PACKAGE) == PackageManager.PERMISSION_GRANTED

    suspend fun grant(context: Context): Boolean {
        if (!isOfficial(context)) return false
        if (hasGrant(context)) return true
        val result = LocalAdb(context).shell(GRANT_COMMAND)
        BetaDiagnostics.event("Home on Fire permission grant exit=${result.exitCode}")
        return result.exitCode == 0 && hasGrant(context)
    }
}
