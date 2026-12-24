package com.lyldz.yekun.ui

import androidx.compose.runtime.Immutable

enum class UpdatePhase {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    ERROR
}

@Immutable
data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val latestVersionName: String? = null,
    val latestVersionCode: Int = 0,
    val releaseNotes: String = "",
    val apkSizeBytes: Long = 0L,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val lastCheckedAtMillis: Long = 0L,
    val autoCheckEnabled: Boolean = true,
    val dismissedVersionCode: Int = 0,
    val showBanner: Boolean = false,
    val showReleaseNotesDialog: Boolean = false,
    val downloadedApkPath: String? = null
) {
    val isChecking: Boolean
        get() = phase == UpdatePhase.CHECKING

    val isDownloading: Boolean
        get() = phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.VERIFYING

    val hasUpdate: Boolean
        get() = latestVersionName != null && phase != UpdatePhase.IDLE && phase != UpdatePhase.CHECKING
}
