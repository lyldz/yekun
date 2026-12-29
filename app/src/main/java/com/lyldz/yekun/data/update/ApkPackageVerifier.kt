package com.lyldz.yekun.data.update

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

/** İndirilen güncelleme APK'sının beklenen paket adı ve sürüm koduyla eşleşmesini denetler. */
internal object ApkPackageVerifier {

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

    @Suppress("DEPRECATION")
    fun verify(context: Context, apkFile: File, release: LatestRelease) {
        val info = context.packageManager
            .getPackageArchiveInfo(apkFile.absolutePath, 0)
            ?: throw UpdateException("İndirilen dosya geçerli bir APK değil.")
        val error = validate(
            packageName = info.packageName,
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            expectedPackageName = context.packageName,
            expectedVersionCode = release.versionCode.toLong()
        )
        if (error != null) throw UpdateException(error)
    }
}
