package com.lyldz.yekun.ui

import com.lyldz.yekun.data.backup.BackupPreview
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.backup.BackupRestoreMode
import com.lyldz.yekun.data.backup.BackupValidator
import com.lyldz.yekun.data.backup.DriveBackupState
import com.lyldz.yekun.data.backup.DriveClientException
import com.lyldz.yekun.data.backup.YekunBackupPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

internal data class BackupUiState(
    val driveBackupState: DriveBackupState = DriveBackupState(),
    val isDriveBusy: Boolean = false,
    val driveBusyMessage: String? = null,
    val pendingRestorePayload: YekunBackupPayload? = null,
    val pendingRestorePreview: BackupPreview? = null,
    val pendingRestoreSource: String? = null
)

/** JSON/Drive yedekleme ve geri yükleme akışının state holder'ı. */
internal class BackupController(
    private val backupRepository: BackupRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val emitEffect: (YekunUiEffect) -> Unit,
    private val onRestoreSucceeded: () -> Unit
) {

    private data class LocalBackupControl(
        val isDriveBusy: Boolean = false,
        val driveBusyMessage: String? = null,
        val pendingRestorePayload: YekunBackupPayload? = null,
        val pendingRestorePreview: BackupPreview? = null,
        val pendingRestoreSource: String? = null
    )

    private val _local = MutableStateFlow(LocalBackupControl())

    val state: Flow<BackupUiState> = combine(
        backupRepository.driveBackupState,
        _local
    ) { drive, ctrl ->
        BackupUiState(
            driveBackupState = drive,
            isDriveBusy = ctrl.isDriveBusy,
            driveBusyMessage = ctrl.driveBusyMessage,
            pendingRestorePayload = ctrl.pendingRestorePayload,
            pendingRestorePreview = ctrl.pendingRestorePreview,
            pendingRestoreSource = ctrl.pendingRestoreSource
        )
    }

    fun requestSafBackupSave() {
        scope.launch {
            runCatching { backupRepository.exportBackupJson() }
                .onSuccess { json ->
                    emitEffect(
                        YekunUiEffect.LaunchSafSave(
                            suggestedFileName = BackupValidator.defaultBackupFileName(LocalDate.now(clock)),
                            jsonContent = json
                        )
                    )
                }
                .onFailure { err ->
                    emitEffect(
                        YekunUiEffect.ShowMessage(
                            "Yedek oluşturulamadı: ${err.message ?: "bilinmeyen hata"}"
                        )
                    )
                }
        }
    }

    fun previewRestore(rawJson: String, source: String) {
        scope.launch {
            backupRepository.parseAndPreview(rawJson)
                .onSuccess { (payload, preview) ->
                    _local.update {
                        it.copy(
                            pendingRestorePayload = payload,
                            pendingRestorePreview = preview,
                            pendingRestoreSource = source
                        )
                    }
                }
                .onFailure { err ->
                    emitEffect(
                        YekunUiEffect.ShowMessage(
                            err.message ?: "Yedek dosyası okunamadı."
                        )
                    )
                }
        }
    }

    fun backupToDrive(accessToken: String, isRetry: Boolean) {
        scope.launch {
            _local.update {
                it.copy(
                    isDriveBusy = true,
                    driveBusyMessage = "Google Drive'a yedekleniyor..."
                )
            }
            backupRepository.uploadBackupToDrive(accessToken)
                .onSuccess {
                    _local.update {
                        it.copy(isDriveBusy = false, driveBusyMessage = null)
                    }
                    emitEffect(YekunUiEffect.ShowMessage("Google Drive'a yedeklendi."))
                }
                .onFailure { err ->
                    handleDriveError(err, isRetry, DrivePendingAction.BACKUP)
                }
        }
    }

    fun restoreFromDrive(accessToken: String, isRetry: Boolean) {
        scope.launch {
            _local.update {
                it.copy(
                    isDriveBusy = true,
                    driveBusyMessage = "Google Drive'dan yedek indiriliyor..."
                )
            }
            backupRepository.downloadBackupFromDrive(accessToken)
                .onSuccess { (_, jsonText) ->
                    _local.update {
                        it.copy(isDriveBusy = false, driveBusyMessage = null)
                    }
                    backupRepository.parseAndPreview(jsonText)
                        .onSuccess { (payload, preview) ->
                            _local.update {
                                it.copy(
                                    pendingRestorePayload = payload,
                                    pendingRestorePreview = preview,
                                    pendingRestoreSource = "Google Drive"
                                )
                            }
                        }
                        .onFailure { err ->
                            emitEffect(
                                YekunUiEffect.ShowMessage(
                                    err.message ?: "Yedek dosyası okunamadı."
                                )
                            )
                        }
                }
                .onFailure { err ->
                    handleDriveError(err, isRetry, DrivePendingAction.RESTORE)
                }
        }
    }

    private fun handleDriveError(
        error: Throwable,
        isRetry: Boolean,
        action: DrivePendingAction
    ) {
        _local.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
        if (error is DriveClientException.Unauthorized && !isRetry) {
            emitEffect(YekunUiEffect.RequestDriveTokenRefresh(action))
        } else {
            emitEffect(
                YekunUiEffect.ShowMessage(
                    error.message ?: "Google Drive işlemi başarısız oldu."
                )
            )
        }
    }

    fun connectDrive(accessToken: String) {
        scope.launch {
            backupRepository.refreshDriveMetadata(accessToken)
                .onSuccess { meta ->
                    _local.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
                    val message = if (meta != null) {
                        "Google Drive bağlandı. Mevcut yedek bulundu."
                    } else {
                        "Google Drive bağlandı."
                    }
                    emitEffect(YekunUiEffect.ShowMessage(message))
                }
                .onFailure { err ->
                    _local.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
                    emitEffect(
                        YekunUiEffect.ShowMessage(
                            "Google Drive bağlandı (yedek bilgisi alınamadı: ${err.message})."
                        )
                    )
                }
        }
    }

    fun disconnectDrive() {
        scope.launch {
            backupRepository.clearDriveState()
            _local.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
            emitEffect(YekunUiEffect.ShowMessage("Google Drive bağlantısı kesildi."))
        }
    }

    fun driveAuthFailed(message: String) {
        _local.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
        emitEffect(YekunUiEffect.ShowMessage(message))
    }

    fun setDriveBusy(busy: Boolean, message: String?) {
        _local.update {
            it.copy(
                isDriveBusy = busy,
                driveBusyMessage = if (busy) message else null
            )
        }
    }

    fun confirmRestore(mode: BackupRestoreMode) {
        val payload = _local.value.pendingRestorePayload
        if (payload == null) {
            clearPendingRestore()
            return
        }
        scope.launch {
            backupRepository
                .restore(
                    payload = payload,
                    mode = mode,
                    applySettings = mode == BackupRestoreMode.REPLACE_ALL
                )
                .onSuccess { result ->
                    _local.update {
                        it.copy(
                            pendingRestorePayload = null,
                            pendingRestorePreview = null,
                            pendingRestoreSource = null
                        )
                    }
                    onRestoreSucceeded()
                    emitEffect(YekunUiEffect.HapticConfirm)
                    val message = when (result.mode) {
                        BackupRestoreMode.REPLACE_ALL ->
                            "${result.insertedTransactions} işlem geri yüklendi."
                        BackupRestoreMode.MERGE_MISSING ->
                            "${result.insertedTransactions} işlem geri yüklendi, " +
                                "${result.skippedTransactions} mevcut kayıt atlandı."
                    }
                    emitEffect(YekunUiEffect.ShowMessage(message))
                }
                .onFailure { err ->
                    clearPendingRestore()
                    emitEffect(
                        YekunUiEffect.ShowMessage(
                            "Geri yükleme başarısız: ${err.message ?: "bilinmeyen hata"}"
                        )
                    )
                }
        }
    }

    fun cancelRestore() {
        clearPendingRestore()
    }

    /** Veri sıfırlamada bekleyen geri yükleme ve Drive mesaj durumunu temizler. */
    fun reset() {
        _local.value = LocalBackupControl()
    }

    private fun clearPendingRestore() {
        _local.update {
            it.copy(
                pendingRestorePayload = null,
                pendingRestorePreview = null,
                pendingRestoreSource = null
            )
        }
    }
}
