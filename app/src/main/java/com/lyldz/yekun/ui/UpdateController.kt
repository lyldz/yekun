package com.lyldz.yekun.ui

import com.lyldz.yekun.data.update.LatestRelease
import com.lyldz.yekun.data.update.UpdateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** Uygulama içi güncelleme denetimi, indirme ve kurulum akışının state holder'ı. */
internal class UpdateController(
    private val repository: UpdateRepository,
    private val scope: CoroutineScope,
    private val emitEffect: (YekunUiEffect) -> Unit
) {

    private data class UpdateSession(
        val phase: UpdatePhase = UpdatePhase.IDLE,
        val release: LatestRelease? = null,
        val progress: Float = 0f,
        val errorMessage: String? = null,
        val downloadedApkPath: String? = null,
        val showReleaseNotesDialog: Boolean = false
    )

    private val _session = MutableStateFlow(UpdateSession())
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    val state: Flow<UpdateUiState> = combine(
        repository.preferencesState,
        _session
    ) { prefs, session ->
        UpdateUiState(
            phase = session.phase,
            latestVersionName = session.release?.versionName,
            latestVersionCode = session.release?.versionCode ?: 0,
            releaseNotes = session.release?.releaseNotes.orEmpty(),
            apkSizeBytes = session.release?.apkSizeBytes ?: 0L,
            progress = session.progress,
            errorMessage = session.errorMessage,
            lastCheckedAtMillis = prefs.lastCheckedAtMillis,
            autoCheckEnabled = prefs.autoCheckEnabled,
            dismissedVersionCode = prefs.dismissedVersionCode,
            showBanner = session.release != null &&
                prefs.dismissedVersionCode != session.release.versionCode,
            showReleaseNotesDialog = session.showReleaseNotesDialog,
            downloadedApkPath = session.downloadedApkPath
        )
    }

    fun checkOnStartupIfEnabled() {
        scope.launch {
            if (repository.preferencesState.first().autoCheckEnabled) {
                checkForUpdates(manual = false)
            }
        }
    }

    fun checkForUpdates(manual: Boolean) {
        if (checkJob?.isActive == true) return
        checkJob = scope.launch {
            _session.update { it.copy(phase = UpdatePhase.CHECKING, errorMessage = null) }
            val result = repository.checkForUpdate()
            result.fold(
                onSuccess = { release ->
                    if (release == null) {
                        _session.update {
                            it.copy(
                                phase = UpdatePhase.IDLE,
                                release = null,
                                progress = 0f,
                                errorMessage = null,
                                downloadedApkPath = null,
                                showReleaseNotesDialog = false
                            )
                        }
                    } else {
                        _session.update {
                            it.copy(
                                phase = UpdatePhase.AVAILABLE,
                                release = release,
                                progress = 0f,
                                errorMessage = null,
                                downloadedApkPath = null,
                                showReleaseNotesDialog = false
                            )
                        }
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _session.update {
                        if (manual) {
                            it.copy(
                                phase = UpdatePhase.ERROR,
                                errorMessage = error.message ?: "Güncelleme denetlenemedi."
                            )
                        } else {
                            it.copy(phase = UpdatePhase.IDLE, errorMessage = null)
                        }
                    }
                }
            )
        }
    }

    fun downloadAndInstallUpdate() {
        val release = _session.value.release ?: return
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _session.update {
                it.copy(
                    phase = UpdatePhase.DOWNLOADING,
                    progress = 0f,
                    errorMessage = null
                )
            }
            val result = repository.downloadApk(
                release = release,
                onProgress = { downloaded, total ->
                    if (total > 0L) {
                        val fraction = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        _session.update { it.copy(progress = fraction) }
                    }
                },
                onVerifying = {
                    _session.update { it.copy(phase = UpdatePhase.VERIFYING) }
                }
            )
            result.fold(
                onSuccess = { file ->
                    _session.update {
                        it.copy(
                            phase = UpdatePhase.READY_TO_INSTALL,
                            progress = 1f,
                            downloadedApkPath = file.absolutePath,
                            errorMessage = null
                        )
                    }
                    launchInstall(file)
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _session.update {
                        it.copy(
                            phase = UpdatePhase.ERROR,
                            errorMessage = error.message ?: "Güncelleme indirilemedi."
                        )
                    }
                }
            )
        }
    }

    fun cancelUpdateDownload() {
        val job = downloadJob ?: return
        if (!job.isActive) return
        downloadJob = null
        job.cancel()
        _session.update {
            it.copy(
                phase = if (it.release != null) UpdatePhase.AVAILABLE else UpdatePhase.IDLE,
                progress = 0f,
                errorMessage = null,
                downloadedApkPath = null
            )
        }
    }

    fun installDownloadedUpdate() {
        val path = _session.value.downloadedApkPath
        if (path == null) {
            emitEffect(YekunUiEffect.ShowMessage("İndirilmiş güncelleme bulunamadı."))
            return
        }
        val file = File(path)
        if (!file.isFile) {
            _session.update {
                it.copy(
                    phase = UpdatePhase.ERROR,
                    errorMessage = "İndirilen güncelleme dosyası bulunamadı."
                )
            }
            return
        }
        scope.launch { launchInstall(file) }
    }

    fun dismissUpdateBanner() {
        val release = _session.value.release ?: return
        scope.launch {
            repository.setDismissedVersionCode(release.versionCode)
        }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        scope.launch { repository.setAutoCheckEnabled(enabled) }
    }

    fun setReleaseNotesDialogVisible(visible: Boolean) {
        _session.update { it.copy(showReleaseNotesDialog = visible) }
    }

    private suspend fun launchInstall(apkFile: File) {
        if (!repository.canRequestPackageInstalls()) {
            emitEffect(YekunUiEffect.OpenInstallPermissionSettings)
            emitEffect(
                YekunUiEffect.ShowMessage(
                    "Kurmak için bilinmeyen kaynaklardan yükleme iznini açın."
                )
            )
            return
        }
        emitEffect(YekunUiEffect.InstallUpdate(apkFile.absolutePath))
    }
}
