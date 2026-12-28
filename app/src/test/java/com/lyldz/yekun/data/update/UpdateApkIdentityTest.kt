package com.lyldz.yekun.data.update

import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * APK kimlik doğrulamasının PackageManager'dan bağımsız karşılaştırma
 * mantığını test eder. Gerçek imzalı APK'nın `getPackageArchiveInfo` ile
 * ayrıştırılması Robolectric'te ayrı bir build/cihaz doğrulaması gerektirir.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateApkIdentityTest {

    @Test
    fun checkApkIdentity_acceptsMatchingNewerSignedArchive() {
        checkApkIdentity(
            archiveInfo = packageInfo(
                packageName = APP_PACKAGE,
                versionCode = 10006,
                signerCerts = arrayOf(CERT_A)
            ),
            installedInfo = packageInfo(
                packageName = APP_PACKAGE,
                versionCode = 10005,
                signerCerts = arrayOf(CERT_A)
            ),
            expectedPackageName = APP_PACKAGE,
            currentVersionCode = 10005L
        )
    }

    @Test
    fun checkApkIdentity_acceptsMultipleSignersRegardlessOfOrder() {
        checkApkIdentity(
            archiveInfo = packageInfo(
                packageName = APP_PACKAGE,
                versionCode = 10006,
                signerCerts = arrayOf(CERT_A, CERT_B)
            ),
            installedInfo = packageInfo(
                packageName = APP_PACKAGE,
                versionCode = 10005,
                signerCerts = arrayOf(CERT_B, CERT_A)
            ),
            expectedPackageName = APP_PACKAGE,
            currentVersionCode = 10005L
        )
    }

    @Test
    fun checkApkIdentity_rejectsDifferentPackageName() {
        val error = expectUpdateFailure {
            checkApkIdentity(
                archiveInfo = packageInfo(
                    packageName = "com.evil.app",
                    versionCode = 10006,
                    signerCerts = arrayOf(CERT_A)
                ),
                installedInfo = packageInfo(
                    packageName = APP_PACKAGE,
                    versionCode = 10005,
                    signerCerts = arrayOf(CERT_A)
                ),
                expectedPackageName = APP_PACKAGE,
                currentVersionCode = 10005L
            )
        }
        assertTrue(error.message.orEmpty().contains("farklı"))
    }

    @Test
    fun checkApkIdentity_rejectsSameOrOlderVersionCode() {
        listOf(10005, 10004).forEach { archiveVersion ->
            val error = expectUpdateFailure {
                checkApkIdentity(
                    archiveInfo = packageInfo(
                        packageName = APP_PACKAGE,
                        versionCode = archiveVersion,
                        signerCerts = arrayOf(CERT_A)
                    ),
                    installedInfo = packageInfo(
                        packageName = APP_PACKAGE,
                        versionCode = 10005,
                        signerCerts = arrayOf(CERT_A)
                    ),
                    expectedPackageName = APP_PACKAGE,
                    currentVersionCode = 10005L
                )
            }
            assertTrue(error.message.orEmpty().contains("yeni değil"))
        }
    }

    @Test
    fun checkApkIdentity_rejectsDifferentSigningCertificate() {
        val error = expectUpdateFailure {
            checkApkIdentity(
                archiveInfo = packageInfo(
                    packageName = APP_PACKAGE,
                    versionCode = 10006,
                    signerCerts = arrayOf(CERT_B)
                ),
                installedInfo = packageInfo(
                    packageName = APP_PACKAGE,
                    versionCode = 10005,
                    signerCerts = arrayOf(CERT_A)
                ),
                expectedPackageName = APP_PACKAGE,
                currentVersionCode = 10005L
            )
        }
        assertTrue(error.message.orEmpty().contains("imza"))
    }

    @Test
    fun checkApkIdentity_rejectsMissingSignerInfo() {
        val archiveWithoutSigners = expectUpdateFailure {
            checkApkIdentity(
                archiveInfo = packageInfo(
                    packageName = APP_PACKAGE,
                    versionCode = 10006,
                    signerCerts = emptyArray()
                ),
                installedInfo = packageInfo(
                    packageName = APP_PACKAGE,
                    versionCode = 10005,
                    signerCerts = arrayOf(CERT_A)
                ),
                expectedPackageName = APP_PACKAGE,
                currentVersionCode = 10005L
            )
        }
        assertTrue(archiveWithoutSigners.message.orEmpty().contains("imza bilgisi"))

        val installedWithoutSigners = expectUpdateFailure {
            checkApkIdentity(
                archiveInfo = packageInfo(
                    packageName = APP_PACKAGE,
                    versionCode = 10006,
                    signerCerts = arrayOf(CERT_A)
                ),
                installedInfo = packageInfo(
                    packageName = APP_PACKAGE,
                    versionCode = 10005,
                    signerCerts = emptyArray()
                ),
                expectedPackageName = APP_PACKAGE,
                currentVersionCode = 10005L
            )
        }
        assertTrue(installedWithoutSigners.message.orEmpty().contains("imza bilgisi"))
    }

    @Suppress("DEPRECATION")
    private fun packageInfo(
        packageName: String,
        versionCode: Int,
        signerCerts: Array<ByteArray>
    ): PackageInfo = PackageInfo().apply {
        this.packageName = packageName
        this.versionCode = versionCode
        setLongVersionCode(versionCode.toLong())
        this.signingInfo = buildSigningInfo(signerCerts)
    }

    private fun buildSigningInfo(signerCerts: Array<ByteArray>): SigningInfo {
        val signingInfo = SigningInfo()
        val signatures = signerCerts.map { Signature(it) }.toTypedArray()
        Shadows.shadowOf(signingInfo).setSignatures(signatures)
        return signingInfo
    }

    private fun expectUpdateFailure(block: () -> Unit): UpdateException {
        try {
            block()
        } catch (error: UpdateException) {
            return error
        }
        throw AssertionError("UpdateException bekleniyordu.")
    }

    private companion object {
        const val APP_PACKAGE = "com.lyldz.yekun"
        val CERT_A = "cert-a".toByteArray()
        val CERT_B = "cert-b".toByteArray()
    }
}
