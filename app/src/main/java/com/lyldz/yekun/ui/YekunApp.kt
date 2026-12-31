package com.lyldz.yekun.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyldz.yekun.data.backup.DriveAuthManager
import com.lyldz.yekun.data.backup.DriveAuthManager.DriveAuthOutcome
import com.lyldz.yekun.domain.DataPortability
import com.lyldz.yekun.domain.LedgerCalculator
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.ui.components.AddTagDialog
import com.lyldz.yekun.ui.components.EditTransactionBottomSheet
import com.lyldz.yekun.ui.components.PeriodSummaryDialog
import com.lyldz.yekun.ui.components.QuickSalaryDialog
import com.lyldz.yekun.ui.components.RenameTagDialog
import com.lyldz.yekun.ui.components.RestoreConfirmationDialog
import com.lyldz.yekun.ui.screens.CurrencyConverterSheet
import com.lyldz.yekun.ui.screens.HistorySheet
import com.lyldz.yekun.ui.screens.MainCalculatorScreen
import com.lyldz.yekun.ui.screens.ReportBottomSheet
import com.lyldz.yekun.ui.screens.SettingsScreen
import com.lyldz.yekun.ui.theme.YekunAppTheme
import com.lyldz.yekun.ui.theme.YekunTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val SheetSlideSpring = spring<IntOffset>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow
)

@Composable
fun YekunApp(
    viewModel: YekunViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onEvent(YekunUiEvent.RefreshCurrentDate)
    }
    YekunAppTheme(themeMode = state.settings.themeMode) {
        YekunAppContent(
            state = state,
            viewModel = viewModel,
            modifier = modifier
        )
    }
}

@Composable
private fun YekunAppContent(
    state: YekunUiState,
    viewModel: YekunViewModel,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = colors.isDark

    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    var pendingDriveAction by remember { mutableStateOf<DrivePendingAction?>(null) }
    var pendingDriveIsRetry by remember { mutableStateOf(false) }
    var pendingSafFile by rememberSaveable { mutableStateOf<String?>(null) }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        }
                    } catch (e: Exception) {
                        null
                    }
                }
                if (text != null) {
                    viewModel.onEvent(YekunUiEvent.SafBackupFileSelected(text))
                } else {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Yedek dosyası okunamadı.")
                }
            }
        }
    }

    val safSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pendingPath = pendingSafFile
        pendingSafFile = null
        if (pendingPath != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    val pendingFile = File(pendingPath)
                    try {
                        if (uri == null || !pendingFile.isFile) {
                            false
                        } else {
                            val content = pendingFile.readText(Charsets.UTF_8)
                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                                    writer.write(content)
                                }
                            } != null
                        }
                    } catch (e: Exception) {
                        false
                    } finally {
                        pendingFile.delete()
                    }
                }
                if (uri != null) {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        if (saved) {
                            "Yedek dosyaya kaydedildi."
                        } else {
                            "Yedek dosyaya kaydedilemedi."
                        }
                    )
                }
            }
        }
    }

    fun dispatchDriveOutcome(
        outcome: DriveAuthOutcome,
        action: DrivePendingAction?,
        isRetry: Boolean
    ) {
        when (outcome) {
            is DriveAuthOutcome.Authorized -> {
                when (action) {
                    DrivePendingAction.CONNECT ->
                        viewModel.onEvent(YekunUiEvent.DriveConnected(outcome.accessToken))
                    DrivePendingAction.BACKUP ->
                        viewModel.onEvent(
                            YekunUiEvent.DriveBackupWithToken(outcome.accessToken, isRetry)
                        )
                    DrivePendingAction.RESTORE ->
                        viewModel.onEvent(
                            YekunUiEvent.DriveRestoreWithToken(outcome.accessToken, isRetry)
                        )
                    null -> Unit
                }
            }
            is DriveAuthOutcome.Failed ->
                viewModel.onEvent(YekunUiEvent.DriveAuthFailed(outcome.userMessage))
            is DriveAuthOutcome.ResolutionRequired ->
                viewModel.onEvent(
                    YekunUiEvent.DriveAuthFailed("Google yetkilendirmesi tamamlanamadı.")
                )
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingDriveAction
        val isRetry = pendingDriveIsRetry
        pendingDriveAction = null
        pendingDriveIsRetry = false
        val outcome = DriveAuthManager.parseResolutionResult(context, result.data)
        dispatchDriveOutcome(outcome, action, isRetry)
    }

    fun launchDriveAuth(action: DrivePendingAction, isRetry: Boolean = false) {
        pendingDriveAction = action
        pendingDriveIsRetry = isRetry
        val busyMessage = when (action) {
            DrivePendingAction.CONNECT -> "Google Drive'a bağlanılıyor..."
            DrivePendingAction.BACKUP -> "Google Drive yetkilendiriliyor..."
            DrivePendingAction.RESTORE -> "Google Drive yetkilendiriliyor..."
        }
        viewModel.onEvent(YekunUiEvent.SetDriveBusy(true, busyMessage))
        DriveAuthManager.authorize(context) { outcome ->
            when (outcome) {
                is DriveAuthOutcome.ResolutionRequired -> {
                    driveAuthLauncher.launch(
                        IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                    )
                }
                is DriveAuthOutcome.Authorized -> {
                    pendingDriveAction = null
                    pendingDriveIsRetry = false
                    dispatchDriveOutcome(outcome, action, isRetry)
                }
                is DriveAuthOutcome.Failed -> {
                    pendingDriveAction = null
                    pendingDriveIsRetry = false
                    dispatchDriveOutcome(outcome, action, isRetry)
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is YekunUiEffect.ShowMessage -> {
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(message = effect.message)
                    }
                }
                is YekunUiEffect.ShowUndoDelete -> {
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = effect.message,
                            actionLabel = "Geri Al",
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.onEvent(YekunUiEvent.UndoDelete(effect.transaction))
                        }
                    }
                }
                is YekunUiEffect.ShareCsv -> shareFile(
                    context = context,
                    fileName = effect.fileName,
                    content = effect.content,
                    mimeType = "text/csv"
                )
                is YekunUiEffect.LaunchSafSave -> {
                    val pendingFile = withContext(Dispatchers.IO) {
                        val file = File(context.cacheDir, "pending_saf_backup.json")
                        try {
                            file.writeText(effect.jsonContent, Charsets.UTF_8)
                            file
                        } catch (e: Exception) {
                            file.delete()
                            null
                        }
                    }
                    if (pendingFile == null) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("Yedek dosyası hazırlanamadı.")
                        }
                    } else {
                        try {
                            pendingSafFile = pendingFile.absolutePath
                            safSaveLauncher.launch(effect.suggestedFileName)
                        } catch (e: Exception) {
                            pendingSafFile = null
                            withContext(Dispatchers.IO) { pendingFile.delete() }
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("Yedek dosyası açılamadı.")
                            }
                        }
                    }
                }
                is YekunUiEffect.RequestDriveTokenRefresh -> {
                    launchDriveAuth(effect.pendingAction, isRetry = true)
                }
                is YekunUiEffect.InstallUpdate -> {
                    val apkFile = File(effect.apkPath)
                    if (!apkFile.isFile) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                "Güncelleme dosyası bulunamadı. Lütfen yeniden indirin."
                            )
                        }
                    } else {
                        try {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                apkFile
                            )
                            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/vnd.android.package-archive")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(installIntent)
                        } catch (e: ActivityNotFoundException) {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("APK yükleyici bulunamadı.")
                            }
                        } catch (e: SecurityException) {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("Kurulum başlatma izni reddedildi.")
                            }
                        } catch (e: IllegalArgumentException) {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("Güncelleme dosyası paylaşılamadı.")
                            }
                        }
                    }
                }
                YekunUiEffect.OpenInstallPermissionSettings -> {
                    val permissionIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        context.startActivity(permissionIntent)
                    } catch (e: ActivityNotFoundException) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("Kurulum izni ayarları açılamadı.")
                        }
                    } catch (e: SecurityException) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("Kurulum izni ayarlarına erişilemedi.")
                        }
                    } catch (e: IllegalArgumentException) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("Kurulum izni ayarları açılamadı.")
                        }
                    }
                }
                YekunUiEffect.HapticConfirm -> {
                    if (viewModel.state.value.settings.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                YekunUiEffect.HapticDelete -> {
                    if (viewModel.state.value.settings.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
        }
    }

    BackHandler(
        enabled = state.showSettingsScreen || state.showHistorySheet || state.showReportSheet ||
            state.showCurrencyConverter
    ) {
        when {
            state.showCurrencyConverter -> viewModel.onEvent(YekunUiEvent.CloseCurrencyConverter)
            state.showSettingsScreen -> viewModel.onEvent(YekunUiEvent.SetSettingsVisible(false))
            state.showHistorySheet -> viewModel.onEvent(YekunUiEvent.SetHistorySheetVisible(false))
            state.showReportSheet -> viewModel.onEvent(YekunUiEvent.SetReportSheetVisible(false))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBackground)
    ) {
        MainCalculatorScreen(
            state = state,
            onEvent = viewModel::onEvent,
            onOpenHistory = { viewModel.onEvent(YekunUiEvent.SetHistorySheetVisible(true)) },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = state.showHistorySheet,
            enter = slideInVertically(animationSpec = SheetSlideSpring) { -it } + fadeIn(),
            exit = slideOutVertically(animationSpec = SheetSlideSpring) { -it } + fadeOut()
        ) {
            HistorySheet(
                state = state,
                onEvent = viewModel::onEvent,
                onClose = { viewModel.onEvent(YekunUiEvent.SetHistorySheetVisible(false)) },
                modifier = Modifier.fillMaxSize()
            )
        }

        AnimatedVisibility(
            visible = state.showSettingsScreen,
            enter = slideInHorizontally(animationSpec = SheetSlideSpring) { it } + fadeIn(),
            exit = slideOutHorizontally(animationSpec = SheetSlideSpring) { it } + fadeOut()
        ) {
            SettingsScreen(
                state = state,
                onEvent = viewModel::onEvent,
                onBack = { viewModel.onEvent(YekunUiEvent.SetSettingsVisible(false)) },
                onConnectDrive = {
                    launchDriveAuth(DrivePendingAction.CONNECT)
                },
                onBackupToDrive = {
                    launchDriveAuth(DrivePendingAction.BACKUP)
                },
                onRestoreFromDrive = {
                    launchDriveAuth(DrivePendingAction.RESTORE)
                },
                onDisconnectDrive = {
                    viewModel.onEvent(
                        YekunUiEvent.SetDriveBusy(
                            true,
                            "Google Drive bağlantısı kesiliyor..."
                        )
                    )
                    DriveAuthManager.revokeAccess(context) { result ->
                        viewModel.onEvent(YekunUiEvent.SetDriveBusy(false))
                        viewModel.onEvent(YekunUiEvent.DriveDisconnected)
                        if (result.isFailure) {
                            val errorMessage = result.exceptionOrNull()?.message
                                ?: "Google hesabı erişim izni kaldırılamadı."
                            scope.launch {
                                snackbarHostState.showSnackbar("Not: $errorMessage")
                            }
                        }
                    }
                },
                onSaveSafBackup = {
                    viewModel.onEvent(YekunUiEvent.RequestSafBackupSave)
                },
                onPickJsonImport = {
                    jsonImportLauncher.launch(arrayOf("application/json", "text/plain"))
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(14.dp),
                containerColor = colors.elevatedCard,
                contentColor = colors.keyContent,
                actionColor = colors.chipSelectedBg
            )
        }

        if (state.update.showReleaseNotesDialog) {
            UpdateReleaseNotesDialog(
                state = state.update,
                onDismiss = {
                    viewModel.onEvent(YekunUiEvent.SetReleaseNotesDialogVisible(false))
                },
                onDownloadAndInstall = {
                    viewModel.onEvent(YekunUiEvent.DownloadAndInstallUpdate)
                },
                onInstallReady = {
                    viewModel.onEvent(YekunUiEvent.InstallDownloadedUpdate)
                },
                onCancelDownload = {
                    viewModel.onEvent(YekunUiEvent.CancelUpdateDownload)
                }
            )
        }

        if (state.showAddTagDialog) {
            AddTagDialog(
                onDismiss = { viewModel.onEvent(YekunUiEvent.SetAddTagDialogVisible(false)) },
                onConfirm = { name, colorHex ->
                    viewModel.onEvent(YekunUiEvent.AddCustomTag(name, colorHex))
                }
            )
        }

        state.editingTag?.let { editingTag ->
            RenameTagDialog(
                tag = editingTag,
                onDismiss = { viewModel.onEvent(YekunUiEvent.SetEditingTag(null)) },
                onRename = { newName ->
                    viewModel.onEvent(YekunUiEvent.RenameTag(editingTag.id, newName))
                },
                onDelete = { viewModel.onEvent(YekunUiEvent.DeleteTag(editingTag.id)) }
            )
        }

        if (state.showQuickSalaryDialog) {
            QuickSalaryDialog(
                currencySymbol = state.settings.currency.symbol,
                monthLabel = PeriodHelper.monthYearLabel(state.selectedMonthKey),
                onDismiss = { viewModel.onEvent(YekunUiEvent.SetQuickSalaryDialogVisible(false)) },
                onConfirm = { rawAmount ->
                    viewModel.onEvent(YekunUiEvent.SubmitQuickSalary(rawAmount))
                }
            )
        }

        state.editingTransaction?.let { editingTransaction ->
            EditTransactionBottomSheet(
                transaction = editingTransaction,
                tags = state.tags,
                currencySymbol = state.settings.currency.symbol,
                onDismiss = { viewModel.onEvent(YekunUiEvent.SetEditingTransaction(null)) },
                onSave = { type, rawAmount, tagId, note ->
                    viewModel.onEvent(
                        YekunUiEvent.UpdateTransaction(
                            original = editingTransaction,
                            type = type,
                            rawAmount = rawAmount,
                            tagId = tagId,
                            note = note
                        )
                    )
                },
                onDelete = {
                    viewModel.onEvent(YekunUiEvent.DeleteTransaction(editingTransaction))
                }
            )
        }

        if (state.showPeriodSummaryDialog) {
            val (reportIncomeKurus, reportExpenseKurus) = remember(state.reportPeriodTransactions) {
                LedgerCalculator.computeTotals(state.reportPeriodTransactions)
            }
            val summaryText = remember(
                state.historyPeriodMeta,
                reportIncomeKurus,
                reportExpenseKurus,
                state.reportTagBreakdown,
                state.settings.currency
            ) {
                DataPortability.buildPeriodSummaryText(
                    periodTitle = state.historyPeriodMeta.title,
                    rangeLabel = state.historyPeriodMeta.rangeLabel,
                    incomeKurus = reportIncomeKurus,
                    expenseKurus = reportExpenseKurus,
                    breakdown = state.reportTagBreakdown,
                    currencySymbol = state.settings.currency.symbol
                )
            }
            PeriodSummaryDialog(
                summaryText = summaryText,
                onDismiss = { viewModel.onEvent(YekunUiEvent.SetPeriodSummaryDialogVisible(false)) },
                onShare = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Yekün Dönem Özeti")
                        putExtra(Intent.EXTRA_TEXT, summaryText)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Dönem Özetini Paylaş")
                    if (context !is Activity) {
                        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                    viewModel.onEvent(YekunUiEvent.SetPeriodSummaryDialogVisible(false))
                }
            )
        }

        if (state.showReportSheet) {
            ReportBottomSheet(
                state = state,
                onEvent = viewModel::onEvent,
                onDismiss = { viewModel.onEvent(YekunUiEvent.SetReportSheetVisible(false)) }
            )
        }

        if (state.showCurrencyConverter) {
            CurrencyConverterSheet(
                state = state.currencyConverter,
                appCurrencyCode = state.settings.currency.name,
                onEvent = viewModel::onEvent,
                onDismiss = { viewModel.onEvent(YekunUiEvent.CloseCurrencyConverter) }
            )
        }

        val pendingRestorePreview = state.pendingRestorePreview
        val pendingRestorePayload = state.pendingRestorePayload
        if (pendingRestorePreview != null && pendingRestorePayload != null) {
            RestoreConfirmationDialog(
                preview = pendingRestorePreview,
                source = state.pendingRestoreSource,
                onConfirm = { mode ->
                    viewModel.onEvent(YekunUiEvent.ConfirmRestore(mode))
                },
                onDismiss = { viewModel.onEvent(YekunUiEvent.CancelRestore) }
            )
        }
    }
}

private suspend fun shareFile(
    context: Context,
    fileName: String,
    content: String,
    mimeType: String
) {
    try {
        val safeName = fileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .ifBlank { "yekun_paylasim.txt" }
        val file = withContext(Dispatchers.IO) {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }
            File(exportDir, safeName).apply {
                writeText(content, Charsets.UTF_8)
            }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Paylaş").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "Paylaşım başlatılamadı: ${e.message ?: "bilinmeyen hata"}",
            Toast.LENGTH_LONG
        ).show()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
