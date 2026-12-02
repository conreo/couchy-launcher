package com.conreo.couchytv.data

import android.content.Context
import android.content.pm.PackageManager
import java.security.MessageDigest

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
        val signingInfo = try {
            context.packageManager.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
        } catch (_: PackageManager.NameNotFoundException) {
            return false
        } ?: return false
        if (signingInfo.hasMultipleSigners()) return false
        val digest = MessageDigest.getInstance("SHA-256")
        return signingInfo.signingCertificateHistory.orEmpty().any {
            MessageDigest.isEqual(certificate, digest.digest(it.toByteArray()))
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
