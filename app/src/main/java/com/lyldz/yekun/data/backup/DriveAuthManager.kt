package com.lyldz.yekun.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.Scopes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object DriveAuthManager {

    private val driveAppDataScope = Scope(Scopes.DRIVE_APPFOLDER)

    sealed interface DriveAuthOutcome {
        data class Authorized(val accessToken: String) : DriveAuthOutcome
        data class ResolutionRequired(val pendingIntent: PendingIntent) : DriveAuthOutcome
        data class Failed(val userMessage: String) : DriveAuthOutcome
    }

    fun authorize(context: Context, onResult: (DriveAuthOutcome) -> Unit) {
        try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(driveAppDataScope))
                .build()

            Identity.getAuthorizationClient(context)
                .authorize(request)
                .addOnSuccessListener { result ->
                    onResult(resolveAuthorizationResult(result))
                }
                .addOnFailureListener { exception ->
                    onResult(DriveAuthOutcome.Failed(mapAuthError(exception)))
                }
        } catch (e: Exception) {
            onResult(DriveAuthOutcome.Failed(mapAuthError(e)))
        }
    }

    suspend fun authorizeSuspend(context: Context): DriveAuthOutcome =
        suspendCancellableCoroutine { continuation ->
            authorize(context) { outcome ->
                if (continuation.isActive) {
                    continuation.resume(outcome)
                }
            }
        }

    fun parseResolutionResult(context: Context, data: Intent?): DriveAuthOutcome {
        if (data == null) {
            return DriveAuthOutcome.Failed("Google yetkilendirme işlemi iptal edildi.")
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            resolveAuthorizationResult(result)
        } catch (e: ApiException) {
            DriveAuthOutcome.Failed(mapAuthError(e))
        } catch (e: Exception) {
            DriveAuthOutcome.Failed(mapAuthError(e))
        }
    }

    fun revokeAccess(context: Context, onComplete: (Result<Unit>) -> Unit) {
        try {
            val request = RevokeAccessRequest.builder()
                .setScopes(listOf(driveAppDataScope))
                .build()

            Identity.getAuthorizationClient(context)
                .revokeAccess(request)
                .addOnSuccessListener { _ ->
                    onComplete(Result.success(Unit))
                }
                .addOnFailureListener { exception ->
                    onComplete(Result.failure(toAuthFailure(exception)))
                }
        } catch (e: Exception) {
            onComplete(Result.failure(toAuthFailure(e)))
        }
    }

    private fun resolveAuthorizationResult(result: AuthorizationResult): DriveAuthOutcome {
        val pendingIntent = result.pendingIntent
        if (result.hasResolution() && pendingIntent != null) {
            return DriveAuthOutcome.ResolutionRequired(pendingIntent)
        }
        val accessToken = result.accessToken
        if (!accessToken.isNullOrBlank()) {
            return DriveAuthOutcome.Authorized(accessToken)
        }
        return DriveAuthOutcome.Failed("Google erişim belirteci alınamadı.")
    }

    private fun toAuthFailure(exception: Throwable): Exception =
        IllegalStateException(mapAuthError(exception), exception)

    private fun mapAuthError(exception: Throwable): String {
        val apiException = exception as? ApiException
        return when (apiException?.statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR -> {
                "Google Cloud Console OAuth istemci yapılandırması " +
                    "(paket adı com.lyldz.yekun ve SHA-1) henüz tanımlı değil."
            }
            CommonStatusCodes.NETWORK_ERROR -> {
                "İnternet bağlantısı kurulamadı. Lütfen bağlantınızı kontrol edin."
            }
            CommonStatusCodes.SIGN_IN_REQUIRED -> {
                "Google hesabına giriş yapılması gerekiyor. Lütfen tekrar deneyin."
            }
            CommonStatusCodes.CANCELED -> {
                "Google yetkilendirme işlemi iptal edildi."
            }
            CommonStatusCodes.TIMEOUT -> {
                "Google yetkilendirme işlemi zaman aşımına uğradı. Lütfen tekrar deneyin."
            }
            CommonStatusCodes.INTERRUPTED -> {
                "Google yetkilendirme işlemi kesintiye uğradı. Lütfen tekrar deneyin."
            }
            CommonStatusCodes.INVALID_ACCOUNT -> {
                "Seçilen Google hesabı geçersiz. Lütfen farklı bir hesapla tekrar deneyin."
            }
            CommonStatusCodes.SERVICE_DISABLED,
            CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED -> {
                "Google Play Hizmetleri güncel değil veya devre dışı. " +
                    "Lütfen Google Play Hizmetleri'ni güncelleyin."
            }
            else -> {
                val statusMessage = apiException?.statusMessage
                if (!statusMessage.isNullOrBlank()) {
                    "Google yetkilendirmesi başarısız oldu: $statusMessage"
                } else {
                    "Google yetkilendirmesi başarısız oldu. Lütfen tekrar deneyin."
                }
            }
        }
    }
}
