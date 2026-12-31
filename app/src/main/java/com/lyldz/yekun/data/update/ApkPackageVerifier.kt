package com.lyldz.yekun.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.security.MessageDigest

/**
 * İndirilen güncelleme APK'sının beklenen paket adı, sürüm kodu ve
 * imza sertifikası SHA-256 parmak iziyle eşleşmesini denetler.
 */
internal object ApkPackageVerifier {

    private data class SigningCerts(
        val sha256s: Set<String>,
        val hasMultipleSigners: Boolean
    )

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    fun validate(
        packageName: String?,
        versionCode: Long,
        expectedPackageName: String,
        expectedVersionCode: Long
    ): String? = when {
        packageName != expectedPackageName ->
            "İndirilen APK farklı bir uygulamaya ait."
        versionCode != expectedVersionCode ->
            "İndirilen APK sürümü beklenen sürümle eşleşmiyor."
        else -> null
    }

    fun validateSignatures(
        apkSignerSha256s: Set<String>,
        expectedSignerSha256s: Set<String>,
        apkHasMultipleSigners: Boolean = false
    ): String? = when {
        apkSignerSha256s.isEmpty() ->
            "İndirilen APK imza bilgisi okunamadı."
        expectedSignerSha256s.isEmpty() ->
            "Kurulu uygulamanın imza bilgisi okunamadı."
        apkHasMultipleSigners && apkSignerSha256s != expectedSignerSha256s ->
            "İndirilen APK imza sertifikası mevcut uygulamayla eşleşmiyor."
        !apkHasMultipleSigners && apkSignerSha256s.intersect(expectedSignerSha256s).isEmpty() ->
            "İndirilen APK imza sertifikası mevcut uygulamayla eşleşmiyor."
        else -> null
    }

    fun validateArchive(
        packageName: String?,
        versionCode: Long,
        expectedPackageName: String,
        expectedVersionCode: Long,
        apkSignerSha256s: Set<String>,
        expectedSignerSha256s: Set<String>,
        apkHasMultipleSigners: Boolean = false
    ): String? =
        validate(packageName, versionCode, expectedPackageName, expectedVersionCode)
            ?: validateSignatures(apkSignerSha256s, expectedSignerSha256s, apkHasMultipleSigners)

    @Suppress("DEPRECATION")
    fun verify(context: Context, apkFile: File, release: LatestRelease) {
        val packageManager = context.packageManager
        val flags = signingFlags()
        val archiveInfo = packageManager
            .getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: throw UpdateException("İndirilen dosya geçerli bir APK değil.")
        val installedInfo = try {
            packageManager.getPackageInfo(context.packageName, flags)
        } catch (_: PackageManager.NameNotFoundException) {
            throw UpdateException("Kurulu uygulamanın imza bilgisi okunamadı.")
        }
        val apkCerts = extractSigningCerts(archiveInfo)
        val installedCerts = extractSigningCerts(installedInfo)
        val error = validateArchive(
            packageName = archiveInfo.packageName,
            versionCode = PackageInfoCompat.getLongVersionCode(archiveInfo),
            expectedPackageName = context.packageName,
            expectedVersionCode = release.versionCode.toLong(),
            apkSignerSha256s = apkCerts.sha256s,
            expectedSignerSha256s = installedCerts.sha256s,
            apkHasMultipleSigners = apkCerts.hasMultipleSigners
        )
        if (error != null) throw UpdateException(error)
    }

    @Suppress("DEPRECATION")
    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }

    @Suppress("DEPRECATION")
    private fun extractSigningCerts(info: PackageInfo): SigningCerts {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return SigningCerts(emptySet(), false)
            val multiple = signingInfo.hasMultipleSigners()
            val signatures = if (multiple) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            val hashes = signatures
                ?.map { sha256Hex(it.toByteArray()) }
                ?.toSet()
                .orEmpty()
            SigningCerts(hashes, multiple)
        } else {
            val hashes = info.signatures
                ?.map { sha256Hex(it.toByteArray()) }
                ?.toSet()
                .orEmpty()
            SigningCerts(hashes, hashes.size > 1)
        }
    }
}
