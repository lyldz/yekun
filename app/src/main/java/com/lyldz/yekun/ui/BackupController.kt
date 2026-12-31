package com.lyldz.yekun.ui

import com.lyldz.yekun.data.backup.BackupPreview
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.backup.BackupRestoreMode
import com.lyldz.yekun.data.backup.BackupValidator
import com.lyldz.yekun.data.backup.DriveBackupState
import com.lyldz.yekun.data.backup.DriveClientException
import com.lyldz.yekun.data.backup.YekunBackupPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
    private var restoreJob: Job? = null
    private var driveRestoreJob: Job? = null
    private var driveBackupJob: Job? = null
    private var driveConnectJob: Job? = null
    private var operationGeneration: Long = 0L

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
        val generation = beginOperation()
        restoreJob?.cancel()
        restoreJob = null
        driveRestoreJob?.cancel()
        driveRestoreJob = null
        _local.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
        scope.launch {
            backupRepository.parseAndPreview(rawJson)
                .onSuccess { (payload, preview) ->
                    if (generation != operationGeneration) return@onSuccess
                    _local.update {
                        it.copy(
                            pendingRestorePayload = payload,
                            pendingRestorePreview = preview,
                            pendingRestoreSource = source
                        )
                    }
                }
                .onFailure { err ->
                    if (generation != operationGeneration) return@onFailure
                    emitEffect(
                        YekunUiEffect.ShowMessage(
                            err.message ?: "Yedek dosyası okunamadı."
                        )
                    )
                }
        }
    }

    fun backupToDrive(accessToken: String, isRetry: Boolean) {
        if (driveBackupJob?.isActive == true) return
        val generation = beginOperation()
        driveConnectJob?.cancel()
        driveConnectJob = null
        driveRestoreJob?.cancel()
        driveRestoreJob = null
        driveBackupJob = scope.launch {
            _local.update {
                it.copy(
                    isDriveBusy = true,
                    driveBusyMessage = "Google Drive'a yedekleniyor..."
                )
            }
            backupRepository.uploadBackupToDrive(accessToken)
                .onSuccess {
                    if (generation != operationGeneration) return@onSuccess
                    _local.update {
                        it.copy(isDriveBusy = false, driveBusyMessage = null)
                    }
                    emitEffect(YekunUiEffect.ShowMessage("Google Drive'a yedeklendi."))
                }
                .onFailure { err ->
                    if (err is CancellationException) return@onFailure
                    if (generation != operationGeneration) return@onFailure
                    handleDriveError(err, isRetry, DrivePendingAction.BACKUP)
                }
        }
    }

    fun restoreFromDrive(accessToken: String, isRetry: Boolean) {
        val generation = beginOperation()
        restoreJob?.cancel()
        restoreJob = null
        driveBackupJob?.cancel()
        driveBackupJob = null
        driveConnectJob?.cancel()
        driveConnectJob = null
        driveRestoreJob?.cancel()
        driveRestoreJob = scope.launch {
            _local.update {
                it.copy(
                    isDriveBusy = true,
                    driveBusyMessage = "Google Drive'dan yedek indiriliyor..."
                )
            }
            val download = backupRepository.downloadBackupFromDrive(accessToken)
            if (generation != operationGeneration) return@launch
            download.onSuccess success@{ (_, jsonText) ->
                if (generation != operationGeneration) return@success
                _local.update {
                    it.copy(isDriveBusy = false, driveBusyMessage = null)
                }
                val parsed = backupRepository.parseAndPreview(jsonText)
                parsed.onSuccess parsed@{ (payload, preview) ->
                    if (generation != operationGeneration) return@parsed
                    _local.update {
                        it.copy(
                            pendingRestorePayload = payload,
                            pendingRestorePreview = preview,
                            pendingRestoreSource = "Google Drive"
                        )
                    }
                }.onFailure parsedFailure@{ err ->
                    if (generation != operationGeneration) return@parsedFailure
                    emitEffect(
                        YekunUiEffect.ShowMessage(
                            err.message ?: "Yedek dosyası okunamadı."
                        )
                    )
                }
            }.onFailure failure@{ err ->
                if (err is CancellationException) return@failure
                if (generation != operationGeneration) return@failure
                handleDriveError(err, isRetry, DrivePendingAction.RESTORE)
            }
        }
    }

    private fun beginOperation(): Long {
        operationGeneration += 1L
        return operationGeneration
    }

    private fun invalidateOperations() {
        beginOperation()
        restoreJob?.cancel()
        restoreJob = null
        driveRestoreJob?.cancel()
        driveRestoreJob = null
        driveBackupJob?.cancel()
        driveBackupJob = null
        driveConnectJob?.cancel()
        driveConnectJob = null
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
        if (driveConnectJob?.isActive == true) return
        val generation = beginOperation()
        driveBackupJob?.cancel()
        driveBackupJob = null
        driveRestoreJob?.cancel()
        driveRestoreJob = null
        driveConnectJob = scope.launch {
            backupRepository.refreshDriveMetadata(accessToken)
                .onSuccess { meta ->
                    if (generation != operationGeneration) return@onSuccess
                    _local.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
                    val message = if (meta != null) {
                        "Google Drive bağlandı. Mevcut yedek bulundu."
                    } else {
                        "Google Drive bağlandı."
                    }
                    emitEffect(YekunUiEffect.ShowMessage(message))
                }
                .onFailure { err ->
                    if (err is CancellationException) return@onFailure
                    if (generation != operationGeneration) return@onFailure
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
        val pendingJobs = listOfNotNull(driveBackupJob, driveConnectJob, driveRestoreJob)
        invalidateOperations()
        val generation = operationGeneration
        scope.launch {
            pendingJobs.forEach { it.join() }
            if (generation != operationGeneration) return@launch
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
        if (restoreJob?.isActive == true) return
        val generation = beginOperation()
        driveRestoreJob?.cancel()
        driveRestoreJob = null
        restoreJob = scope.launch {
            val result = backupRepository.restore(
                payload = payload,
                mode = mode,
                applySettings = mode == BackupRestoreMode.REPLACE_ALL
            )
            if (generation != operationGeneration) return@launch
            result.onSuccess { restored ->
                if (generation != operationGeneration) return@onSuccess
                _local.update {
                    it.copy(
                        pendingRestorePayload = null,
                        pendingRestorePreview = null,
                        pendingRestoreSource = null
                    )
                }
                onRestoreSucceeded()
                emitEffect(YekunUiEffect.HapticConfirm)
                val message = when (restored.mode) {
                    BackupRestoreMode.REPLACE_ALL ->
                        "${restored.insertedTransactions} işlem geri yüklendi."
                    BackupRestoreMode.MERGE_MISSING ->
                        "${restored.insertedTransactions} işlem geri yüklendi, " +
                            "${restored.skippedTransactions} mevcut kayıt atlandı."
                }
                emitEffect(YekunUiEffect.ShowMessage(message))
            }.onFailure { err ->
                if (err is CancellationException) return@onFailure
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
        invalidateOperations()
        clearPendingRestore()
    }

    /** Veri sıfırlamada bekleyen geri yükleme ve Drive mesaj durumunu temizler. */
    fun reset() {
        invalidateOperations()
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
