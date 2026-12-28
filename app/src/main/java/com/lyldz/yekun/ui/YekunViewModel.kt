package com.lyldz.yekun.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lyldz.yekun.data.YekunRepository
import com.lyldz.yekun.data.backup.BackupPreview
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.backup.BackupRestoreMode
import com.lyldz.yekun.data.backup.BackupValidator
import com.lyldz.yekun.data.backup.DriveBackupState
import com.lyldz.yekun.data.backup.DriveClientException
import com.lyldz.yekun.data.backup.YekunBackupPayload
import com.lyldz.yekun.data.currency.ExchangeRateRepository
import com.lyldz.yekun.data.update.LatestRelease
import com.lyldz.yekun.data.update.UpdateRepository
import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.CurrencyConverter
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.HistoryFilter
import com.lyldz.yekun.domain.LedgerCalculator
import com.lyldz.yekun.domain.MonthSummary
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.TagKind
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.domain.UserSettings
import com.lyldz.yekun.domain.toTagKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private data class LocalUiControl(
    val selectedMonthKey: String,
    val today: LocalDate = LocalDate.now(),
    val inputType: TransactionType = TransactionType.EXPENSE,
    val rawInput: String = "",
    val selectedTagId: Long? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ACTIVE_MONTH,
    val historyTagFilterId: Long? = null,
    val showHistorySheet: Boolean = false,
    val showReportSheet: Boolean = false,
    val showSettingsScreen: Boolean = false,
    val showAddTagDialog: Boolean = false,
    val editingTag: Tag? = null,
    val editingTransaction: Transaction? = null,
    val showQuickSalaryDialog: Boolean = false,
    val showPeriodSummaryDialog: Boolean = false,
    val pulseTick: Int = 0,
    val isDriveBusy: Boolean = false,
    val driveBusyMessage: String? = null,
    val pendingRestorePayload: YekunBackupPayload? = null,
    val pendingRestorePreview: BackupPreview? = null,
    val pendingRestoreSource: String? = null,
    val currencyConverter: CurrencyConverterUiState = CurrencyConverterUiState()
)

private data class UpdateSession(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val release: LatestRelease? = null,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val downloadedApkPath: String? = null,
    val showReleaseNotesDialog: Boolean = false
)

class YekunViewModel(
    private val repository: YekunRepository,
    private val backupRepository: BackupRepository,
    private val updateRepository: UpdateRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val clearLocalArtifacts: () -> Unit = {}
) : ViewModel() {

    private val initialToday: LocalDate =
        Instant.ofEpochMilli(nowProvider()).atZone(zoneId).toLocalDate()
    private val initialMonthKey: String = PeriodHelper.monthKeyOf(YearMonth.from(initialToday))

    private val _control = MutableStateFlow(
        LocalUiControl(selectedMonthKey = initialMonthKey, today = initialToday)
    )
    private val _updateSession = MutableStateFlow(UpdateSession())

    private val _effects = Channel<YekunUiEffect>(Channel.BUFFERED)
    val effects: Flow<YekunUiEffect> = _effects.receiveAsFlow()

    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var exchangeRatesJob: Job? = null
    private var pendingDriveAction: DrivePendingAction? = null
    private var pendingDriveIsRetry: Boolean = false
    private var pendingSafContent: String? = null

    private val updateState: StateFlow<UpdateUiState> = combine(
        updateRepository.preferencesState,
        _updateSession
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
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UpdateUiState()
    )

    private val baseState: StateFlow<YekunUiState> = combine(
        repository.allTransactions,
        repository.allTags,
        repository.settings,
        backupRepository.driveBackupState,
        _control
    ) { transactions, tags, settings, driveState, ctrl ->
        buildUiState(transactions, tags, settings, driveState, ctrl)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = YekunUiState(
            selectedMonthKey = initialMonthKey,
            activeMonthPillLabel = PeriodHelper.activeMonthPillLabel(initialMonthKey, initialToday),
            lastTwelveMonthKeys = PeriodHelper.lastTwelveMonthKeys(YearMonth.from(initialToday))
        )
    )

    val state: StateFlow<YekunUiState> = combine(
        baseState,
        updateState
    ) { base, update ->
        base.copy(update = update)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = YekunUiState(
            selectedMonthKey = initialMonthKey,
            activeMonthPillLabel = PeriodHelper.activeMonthPillLabel(initialMonthKey, initialToday),
            lastTwelveMonthKeys = PeriodHelper.lastTwelveMonthKeys(YearMonth.from(initialToday))
        )
    )

    init {
        viewModelScope.launch {
            val prefs = updateRepository.preferencesState.first()
            if (prefs.autoCheckEnabled) {
                checkForUpdates(manual = false)
            }
        }
        // Keep "today"/month labels fresh across midnight while the app stays open.
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                syncToday()
            }
        }
    }

    fun onEvent(event: YekunUiEvent) {
        syncToday()
        when (event) {
            is YekunUiEvent.DigitPressed ->
                _control.update { it.copy(rawInput = TurkishCurrencyFormatter.appendDigit(it.rawInput, event.digit)) }

            YekunUiEvent.CommaPressed ->
                _control.update { it.copy(rawInput = TurkishCurrencyFormatter.appendComma(it.rawInput)) }

            YekunUiEvent.BackspacePressed ->
                _control.update { it.copy(rawInput = TurkishCurrencyFormatter.backspace(it.rawInput)) }

            YekunUiEvent.ClearInput ->
                _control.update { it.copy(rawInput = "") }

            is YekunUiEvent.InputTypeChanged ->
                _control.update { it.copy(inputType = event.type, selectedTagId = null) }

            is YekunUiEvent.TagSelected ->
                _control.update { it.copy(selectedTagId = event.tagId) }

            YekunUiEvent.SubmitTransaction -> submitCurrentTransaction()

            is YekunUiEvent.SelectMonth ->
                _control.update {
                    it.copy(
                        selectedMonthKey = event.monthKey,
                        historyFilter = HistoryFilter.ACTIVE_MONTH
                    )
                }

            is YekunUiEvent.SelectHistoryFilter ->
                _control.update { it.copy(historyFilter = event.filter) }

            is YekunUiEvent.FilterHistoryByTag ->
                _control.update {
                    it.copy(
                        historyTagFilterId = event.tagId,
                        showReportSheet = if (event.tagId != null) false else it.showReportSheet,
                        showHistorySheet = if (event.tagId != null) true else it.showHistorySheet
                    )
                }

            is YekunUiEvent.SetHistorySheetVisible ->
                _control.update { it.copy(showHistorySheet = event.visible) }

            is YekunUiEvent.SetReportSheetVisible ->
                _control.update { it.copy(showReportSheet = event.visible) }

            is YekunUiEvent.SetSettingsVisible ->
                _control.update { it.copy(showSettingsScreen = event.visible) }

            is YekunUiEvent.SetAddTagDialogVisible ->
                _control.update { it.copy(showAddTagDialog = event.visible) }

            is YekunUiEvent.SetEditingTag ->
                _control.update { it.copy(editingTag = event.tag) }

            is YekunUiEvent.SetEditingTransaction ->
                _control.update { it.copy(editingTransaction = event.transaction) }

            is YekunUiEvent.SetQuickSalaryDialogVisible ->
                _control.update { it.copy(showQuickSalaryDialog = event.visible) }

            is YekunUiEvent.SetPeriodSummaryDialogVisible ->
                _control.update { it.copy(showPeriodSummaryDialog = event.visible) }

            YekunUiEvent.DismissQuickStartHint ->
                viewModelScope.launch { repository.setQuickStartDismissed(true) }

            is YekunUiEvent.SubmitQuickSalary -> submitQuickSalary(event.rawAmount)
            is YekunUiEvent.AddCustomTag -> addCustomTag(event.name, event.colorHex)
            is YekunUiEvent.RenameTag -> renameTag(event.tagId, event.newName)
            is YekunUiEvent.DeleteTag -> deleteTag(event.tagId)
            is YekunUiEvent.UpdateTransaction -> updateTransaction(event)
            is YekunUiEvent.DeleteTransaction -> deleteTransaction(event.transaction)
            is YekunUiEvent.UndoDelete -> undoDelete(event.transaction)

            is YekunUiEvent.SetThemeMode ->
                launchPersist("Tema kaydedilemedi.") { repository.setThemeMode(event.mode) }

            is YekunUiEvent.SetGlowEnabled ->
                launchPersist("Parıltı ayarı kaydedilemedi.") {
                    repository.setGlowEnabled(event.enabled)
                }

            is YekunUiEvent.SetCurrency ->
                launchPersist("Para birimi kaydedilemedi.") {
                    repository.setCurrency(event.currency)
                }

            is YekunUiEvent.SetHapticsEnabled ->
                launchPersist("Titreşim ayarı kaydedilemedi.") {
                    repository.setHapticsEnabled(event.enabled)
                }

            YekunUiEvent.CheckForUpdates -> checkForUpdates(manual = true)
            YekunUiEvent.DownloadAndInstallUpdate -> downloadAndInstallUpdate()
            YekunUiEvent.CancelUpdateDownload -> cancelUpdateDownload()
            YekunUiEvent.InstallDownloadedUpdate -> installDownloadedUpdate()
            YekunUiEvent.DismissUpdateBanner -> dismissUpdateBanner()
            is YekunUiEvent.SetAutoUpdateCheckEnabled ->
                launchPersist("Güncelleme ayarı kaydedilemedi.") {
                    updateRepository.setAutoCheckEnabled(event.enabled)
                }
            is YekunUiEvent.SetReleaseNotesDialogVisible ->
                _updateSession.update { it.copy(showReleaseNotesDialog = event.visible) }

            YekunUiEvent.RequestExportCsv -> exportCsv()
            YekunUiEvent.RequestExportReportCsv -> exportCsv(periodScoped = true)
            YekunUiEvent.ResetAllData -> resetAllData()
            YekunUiEvent.RequestSafBackupSave -> requestSafBackupSave()
            is YekunUiEvent.SafBackupFileSelected ->
                previewRestore(event.jsonText, source = "Dosya")
            is YekunUiEvent.DriveBackupWithToken ->
                backupToDrive(event.accessToken, event.isRetry)
            is YekunUiEvent.DriveRestoreWithToken ->
                restoreFromDrive(event.accessToken, event.isRetry)
            is YekunUiEvent.DriveConnected -> connectDrive(event.accessToken)
            YekunUiEvent.DriveDisconnected -> disconnectDrive()
            is YekunUiEvent.DriveAuthFailed -> driveAuthFailed(event.message)
            is YekunUiEvent.SetDriveBusy ->
                _control.update {
                    it.copy(
                        isDriveBusy = event.busy,
                        driveBusyMessage = if (event.busy) event.message else null
                    )
                }
            is YekunUiEvent.ConfirmRestore -> confirmRestore(event.mode)
            YekunUiEvent.CancelRestore -> clearPendingRestore()

            YekunUiEvent.OpenCurrencyConverter -> openCurrencyConverter()
            is YekunUiEvent.SetConverterAmount ->
                if (CurrencyConverter.isValidAmountInput(event.amount)) {
                    updateConverter { it.copy(amountInput = event.amount, transferError = null) }
                }
            is YekunUiEvent.SetConverterFrom ->
                updateConverter { it.copy(fromCode = event.code, transferError = null) }
            is YekunUiEvent.SetConverterTo ->
                updateConverter { it.copy(toCode = event.code, transferError = null) }
            YekunUiEvent.SwapConverterCurrencies ->
                updateConverter {
                    it.copy(fromCode = it.toCode, toCode = it.fromCode, transferError = null)
                }
            YekunUiEvent.RefreshExchangeRates -> refreshExchangeRates()
            YekunUiEvent.TransferConvertedAmount -> transferConvertedAmount()
            YekunUiEvent.CloseCurrencyConverter -> closeCurrencyConverter()
            YekunUiEvent.RefreshClock -> Unit
        }
    }

    private fun buildUiState(
        transactions: List<Transaction>,
        tags: List<Tag>,
        settings: UserSettings,
        driveBackupState: DriveBackupState,
        ctrl: LocalUiControl
    ): YekunUiState {
        val today = ctrl.today
        val currentYearMonth = YearMonth.from(today)
        val monthKeys = PeriodHelper.lastTwelveMonthKeys(currentYearMonth)
        val summaries = LedgerCalculator.computeLast12MonthsSummaries(currentYearMonth, transactions)
        val activeSummary = LedgerCalculator.computeMonthSummary(ctrl.selectedMonthKey, transactions)
        val balanceStatus = LedgerCalculator.computeBalanceStatus(
            incomeKurus = activeSummary.totalIncomeKurus,
            expenseKurus = activeSummary.totalExpenseKurus
        )

        val availableTags = tags.filter { it.kind == ctrl.inputType.toTagKind() }
        val resolvedSelectedTagId = if (
            ctrl.selectedTagId != null && availableTags.any { it.id == ctrl.selectedTagId }
        ) {
            ctrl.selectedTagId
        } else {
            availableTags.firstOrNull()?.id
        }

        val resolvedTagFilterId = ctrl.historyTagFilterId?.takeIf { id -> tags.any { it.id == id } }

        val periodTransactionsUnfilteredByTag = LedgerCalculator.filterTransactions(
            allTransactions = transactions,
            selectedMonthKey = ctrl.selectedMonthKey,
            filter = ctrl.historyFilter,
            selectedTagId = null,
            today = today
        )

        val filteredHistory = if (resolvedTagFilterId != null) {
            periodTransactionsUnfilteredByTag.filter { it.tagId == resolvedTagFilterId }
        } else {
            periodTransactionsUnfilteredByTag
        }

        val (historyIncome, historyExpense) = LedgerCalculator.computeTotals(filteredHistory)
        val dayGroups = LedgerCalculator.groupByDay(filteredHistory, today = today)
        val (reportIncome, reportExpense) =
            LedgerCalculator.computeTotals(periodTransactionsUnfilteredByTag)
        val reportSummary = MonthSummary(
            monthKey = ctrl.selectedMonthKey,
            totalIncomeKurus = reportIncome,
            totalExpenseKurus = reportExpense,
            transactionCount = periodTransactionsUnfilteredByTag.size
        )
        val reportBalanceStatus =
            LedgerCalculator.computeBalanceStatus(reportIncome, reportExpense)
        val tagBreakdown = LedgerCalculator.computeTagBreakdown(
            transactions = periodTransactionsUnfilteredByTag,
            tags = tags,
            type = TransactionType.EXPENSE
        )
        val periodMeta = LedgerCalculator.computePeriodMeta(
            filter = ctrl.historyFilter,
            selectedMonthKey = ctrl.selectedMonthKey,
            allTransactions = transactions,
            today = today
        )

        return YekunUiState(
            settings = settings,
            selectedMonthKey = ctrl.selectedMonthKey,
            activeMonthPillLabel = PeriodHelper.activeMonthPillLabel(ctrl.selectedMonthKey, today),
            lastTwelveMonthKeys = monthKeys,
            twelveMonthSummaries = summaries,
            activeMonthSummary = activeSummary,
            balanceStatus = balanceStatus,
            inputType = ctrl.inputType,
            rawInput = ctrl.rawInput,
            tags = tags,
            selectedTagId = resolvedSelectedTagId,
            historyFilter = ctrl.historyFilter,
            historyTagFilterId = resolvedTagFilterId,
            historyPeriodMeta = periodMeta,
            historyIncomeKurus = historyIncome,
            historyExpenseKurus = historyExpense,
            dayGroups = dayGroups,
            reportTagBreakdown = tagBreakdown,
            reportPeriodTransactions = periodTransactionsUnfilteredByTag,
            reportSummary = reportSummary,
            reportBalanceStatus = reportBalanceStatus,
            totalTransactionCount = transactions.size,
            showQuickStartHint = transactions.isEmpty() && !settings.quickStartDismissed,
            showReportSheet = ctrl.showReportSheet,
            showHistorySheet = ctrl.showHistorySheet,
            showSettingsScreen = ctrl.showSettingsScreen,
            showAddTagDialog = ctrl.showAddTagDialog,
            editingTag = ctrl.editingTag,
            editingTransaction = ctrl.editingTransaction,
            showQuickSalaryDialog = ctrl.showQuickSalaryDialog,
            showPeriodSummaryDialog = ctrl.showPeriodSummaryDialog,
            pulseTick = ctrl.pulseTick,
            driveBackupState = driveBackupState,
            isDriveBusy = ctrl.isDriveBusy,
            driveBusyMessage = ctrl.driveBusyMessage,
            pendingRestorePayload = ctrl.pendingRestorePayload,
            pendingRestorePreview = ctrl.pendingRestorePreview,
            pendingRestoreSource = ctrl.pendingRestoreSource,
            currencyConverter = ctrl.currencyConverter,
            isReady = true
        )
    }

    private fun submitCurrentTransaction() {
        syncToday()
        val snapshot = state.value
        if (!snapshot.isReady) {
            emitEffect(YekunUiEffect.ShowMessage("Veriler yükleniyor, lütfen bekleyin."))
            return
        }
        val effectiveMonthKey = _control.value.selectedMonthKey
        val kurus = TurkishCurrencyFormatter.parseToKurus(snapshot.rawInput)
        if (kurus <= 0L) {
            emitEffect(YekunUiEffect.ShowMessage("Kaydetmek için tutar girin."))
            return
        }

        val timestamp = resolveTimestampForMonth(effectiveMonthKey)
        val chosenTag = snapshot.selectedTag?.takeIf {
            it.kind == snapshot.inputType.toTagKind()
        }

        viewModelScope.launch {
            repository.addTransaction(
                type = snapshot.inputType,
                amountKurus = kurus,
                tag = chosenTag,
                timestampMillis = timestamp,
                monthKey = effectiveMonthKey
            )
            if (snapshot.showQuickStartHint) {
                runCatching { repository.setQuickStartDismissed(true) }
            }
            _control.update {
                it.copy(
                    rawInput = "",
                    pulseTick = it.pulseTick + 1
                )
            }
            _effects.send(YekunUiEffect.HapticConfirm)
        }
    }

    private fun submitQuickSalary(rawAmount: String) {
        val kurus = TurkishCurrencyFormatter.parseDialogAmount(rawAmount) ?: 0L
        if (kurus <= 0L) {
            emitEffect(
                YekunUiEffect.ShowMessage(
                    "Geçerli bir maaş tutarı girin (en fazla 10 tam hane, 2 ondalık)."
                )
            )
            return
        }
        syncToday()
        val snapshot = state.value
        if (!snapshot.isReady) {
            emitEffect(YekunUiEffect.ShowMessage("Veriler yükleniyor, lütfen bekleyin."))
            return
        }
        val effectiveMonthKey = _control.value.selectedMonthKey
        val timestamp = resolveTimestampForMonth(effectiveMonthKey)
        val salaryTag = snapshot.tags.firstOrNull {
            it.name.equals("Maaş", ignoreCase = true) && it.kind == TagKind.INCOME
        } ?: snapshot.tags.firstOrNull { it.name.equals("Maaş", ignoreCase = true) }

        viewModelScope.launch {
            repository.addTransaction(
                type = TransactionType.INCOME,
                amountKurus = kurus,
                tag = salaryTag ?: Tag(
                    id = 0L,
                    name = "Maaş",
                    colorHex = 0xFF2DD4BFL,
                    kind = TagKind.INCOME
                ),
                note = "Aylık maaş",
                timestampMillis = timestamp,
                monthKey = effectiveMonthKey
            )
            runCatching { repository.setQuickStartDismissed(true) }
            _control.update {
                it.copy(
                    showQuickSalaryDialog = false,
                    pulseTick = it.pulseTick + 1
                )
            }
            _effects.send(YekunUiEffect.HapticConfirm)
        }
    }

    private fun resolveTimestampForMonth(monthKey: String): Long {
        val nowMillis = nowProvider()
        val nowDate = syncToday(nowMillis)
        val selected = PeriodHelper.parseYearMonth(monthKey)
        val currentYearMonth = YearMonth.from(nowDate)
        return if (selected == currentYearMonth) {
            nowMillis
        } else {
            val nowTime = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalTime()
            val clampedDay = nowDate.dayOfMonth.coerceAtMost(selected.lengthOfMonth())
            selected.atDay(clampedDay).atTime(nowTime).atZone(zoneId).toInstant().toEpochMilli()
        }
    }

    /**
     * Refreshes the date-derived UI state. If the user was looking at the
     * previously-current month and the month rolls over, selection follows the
     * new month; an explicitly selected older month is kept.
     */
    private fun syncToday(nowMillis: Long = nowProvider()): LocalDate {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val current = _control.value
        if (now == current.today) return now
        val oldMonth = PeriodHelper.monthKeyOf(YearMonth.from(current.today))
        val newMonth = PeriodHelper.monthKeyOf(YearMonth.from(now))
        val newSelected = if (current.selectedMonthKey == oldMonth) newMonth else current.selectedMonthKey
        _control.update { it.copy(today = now, selectedMonthKey = newSelected) }
        return now
    }

    private fun addCustomTag(name: String, colorHex: Long?) {
        val kind = _control.value.inputType.toTagKind()
        viewModelScope.launch {
            repository.addTag(name, colorHex, kind)
                .onSuccess { created ->
                    _control.update {
                        it.copy(
                            showAddTagDialog = false,
                            selectedTagId = created.id
                        )
                    }
                    _effects.send(YekunUiEffect.ShowMessage("\"${created.name}\" etiketi eklendi."))
                }
                .onFailure { err ->
                    _effects.send(YekunUiEffect.ShowMessage(err.message ?: "Etiket eklenemedi."))
                }
        }
    }

    private fun renameTag(tagId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameTag(tagId, newName)
                .onSuccess {
                    _control.update { it.copy(editingTag = null) }
                    _effects.send(YekunUiEffect.ShowMessage("Etiket güncellendi."))
                }
                .onFailure { err ->
                    _effects.send(YekunUiEffect.ShowMessage(err.message ?: "Etiket güncellenemedi."))
                }
        }
    }

    private fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
            _control.update {
                it.copy(
                    editingTag = null,
                    selectedTagId = if (it.selectedTagId == tagId) null else it.selectedTagId,
                    historyTagFilterId = if (it.historyTagFilterId == tagId) null else it.historyTagFilterId
                )
            }
            _effects.send(YekunUiEffect.HapticDelete)
            _effects.send(YekunUiEffect.ShowMessage("Etiket silindi."))
        }
    }

    private fun updateTransaction(event: YekunUiEvent.UpdateTransaction) {
        val kurus = TurkishCurrencyFormatter.parseDialogAmount(event.rawAmount) ?: 0L
        if (kurus <= 0L) {
            emitEffect(
                YekunUiEffect.ShowMessage(
                    "Geçerli bir tutar girin (en fazla 10 tam hane, 2 ondalık)."
                )
            )
            return
        }
        val tag = event.tagId?.let { id -> state.value.tags.firstOrNull { it.id == id } }
        val resolvedTagName = tag?.name ?: event.original.tagName
        val updated = event.original.copy(
            type = event.type,
            amountKurus = kurus,
            tagId = tag?.id,
            tagName = resolvedTagName,
            note = event.note.trim()
        )
        viewModelScope.launch {
            repository.updateTransaction(updated)
            _control.update {
                it.copy(
                    editingTransaction = null,
                    pulseTick = it.pulseTick + 1
                )
            }
            _effects.send(YekunUiEffect.HapticConfirm)
            _effects.send(YekunUiEffect.ShowMessage("İşlem güncellendi."))
        }
    }

    private fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction.id)
            _control.update {
                it.copy(
                    editingTransaction = null,
                    pulseTick = it.pulseTick + 1
                )
            }
            _effects.send(YekunUiEffect.HapticDelete)
            _effects.send(
                YekunUiEffect.ShowUndoDelete(
                    transaction = transaction,
                    message = "${transaction.tagName} kaydı silindi."
                )
            )
        }
    }

    private fun undoDelete(transaction: Transaction) {
        viewModelScope.launch {
            repository.restoreTransaction(transaction)
            _control.update { it.copy(pulseTick = it.pulseTick + 1) }
            _effects.send(YekunUiEffect.ShowMessage("Kayıt geri alındı."))
        }
    }

    private fun exportCsv(periodScoped: Boolean = false) {
        val snapshot = state.value
        viewModelScope.launch {
            val transactions = if (periodScoped) snapshot.reportPeriodTransactions else null
            val csv = repository.exportCsv(
                currencySymbol = snapshot.settings.currency.symbol,
                transactionsOverride = transactions
            )
            val fileName = if (periodScoped) {
                when (snapshot.historyFilter) {
                    HistoryFilter.ACTIVE_MONTH -> "yekun_kasa_${snapshot.selectedMonthKey}.csv"
                    HistoryFilter.LAST_7_DAYS -> "yekun_kasa_son7gun.csv"
                    HistoryFilter.LAST_14_DAYS -> "yekun_kasa_son14gun.csv"
                    HistoryFilter.ALL_TIME -> "yekun_kasa_tum.csv"
                }
            } else {
                "yekun_kasa_tum.csv"
            }
            _effects.send(YekunUiEffect.ShareCsv(fileName = fileName, content = csv))
        }
    }

    private fun resetAllData() {
        viewModelScope.launch {
            runCatching { repository.resetAllData() }
                .onSuccess {
                    // K-26: paylaşım kopyaları ve indirilen güncelleme APK'sı da temizlenir.
                    runCatching { clearLocalArtifacts() }
                    val nowDate = syncToday()
                    _control.update {
                        LocalUiControl(
                            selectedMonthKey = PeriodHelper.monthKeyOf(YearMonth.from(nowDate)),
                            today = nowDate,
                            pulseTick = it.pulseTick + 1
                        )
                    }
                    _effects.send(YekunUiEffect.HapticDelete)
                    _effects.send(YekunUiEffect.ShowMessage("Tüm veriler sıfırlandı."))
                }
                .onFailure {
                    _effects.send(
                        YekunUiEffect.ShowMessage(
                            "Sıfırlama tamamlanamadı. Lütfen tekrar deneyin."
                        )
                    )
                }
        }
    }

    private fun requestSafBackupSave() {
        viewModelScope.launch {
            runCatching { backupRepository.exportBackupJson() }
                .onSuccess { json ->
                    _effects.send(
                        YekunUiEffect.LaunchSafSave(
                            suggestedFileName = BackupValidator.defaultBackupFileName(),
                            jsonContent = json
                        )
                    )
                }
                .onFailure {
                    _effects.send(
                        YekunUiEffect.ShowMessage(
                            "Yedek oluşturulamadı. Lütfen tekrar deneyin."
                        )
                    )
                }
        }
    }

    private fun previewRestore(rawJson: String, source: String) {
        viewModelScope.launch {
            backupRepository.parseAndPreview(rawJson)
                .onSuccess { (payload, preview) ->
                    _control.update {
                        it.copy(
                            pendingRestorePayload = payload,
                            pendingRestorePreview = preview,
                            pendingRestoreSource = source
                        )
                    }
                }
                .onFailure { err ->
                    _effects.send(
                        YekunUiEffect.ShowMessage(
                            err.message ?: "Yedek dosyası okunamadı."
                        )
                    )
                }
        }
    }

    private fun backupToDrive(accessToken: String, isRetry: Boolean) {
        viewModelScope.launch {
            _control.update {
                it.copy(
                    isDriveBusy = true,
                    driveBusyMessage = "Google Drive'a yedekleniyor..."
                )
            }
            backupRepository.uploadBackupToDrive(accessToken)
                .onSuccess {
                    _control.update {
                        it.copy(isDriveBusy = false, driveBusyMessage = null)
                    }
                    _effects.send(
                        YekunUiEffect.ShowMessage("Google Drive'a yedeklendi.")
                    )
                }
                .onFailure { err ->
                    handleDriveError(err, isRetry, DrivePendingAction.BACKUP)
                }
        }
    }

    private fun restoreFromDrive(accessToken: String, isRetry: Boolean) {
        viewModelScope.launch {
            _control.update {
                it.copy(
                    isDriveBusy = true,
                    driveBusyMessage = "Google Drive'dan yedek indiriliyor..."
                )
            }
            backupRepository.downloadBackupFromDrive(accessToken)
                .onSuccess { (_, jsonText) ->
                    _control.update {
                        it.copy(isDriveBusy = false, driveBusyMessage = null)
                    }
                    backupRepository.parseAndPreview(jsonText)
                        .onSuccess { (payload, preview) ->
                            _control.update {
                                it.copy(
                                    pendingRestorePayload = payload,
                                    pendingRestorePreview = preview,
                                    pendingRestoreSource = "Google Drive"
                                )
                            }
                        }
                        .onFailure { err ->
                            _effects.send(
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

    private suspend fun handleDriveError(
        error: Throwable,
        isRetry: Boolean,
        action: DrivePendingAction
    ) {
        _control.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
        if (error is DriveClientException.Unauthorized && !isRetry) {
            _effects.send(YekunUiEffect.RequestDriveTokenRefresh(action))
        } else {
            _effects.send(
                YekunUiEffect.ShowMessage(
                    driveUserMessage(
                        error,
                        "Google Drive işlemi başarısız oldu. Lütfen tekrar deneyin."
                    )
                )
            )
        }
    }

    /** Drive katmanı kullanıcıya gösterilebilir Türkçe mesajlar üretir; ham istisna metni sızdırılmaz. */
    private fun driveUserMessage(error: Throwable?, fallback: String): String =
        (error as? DriveClientException)?.message?.takeIf { it.isNotBlank() } ?: fallback

    private fun connectDrive(accessToken: String) {
        viewModelScope.launch {
            backupRepository.refreshDriveMetadata(accessToken)
                .onSuccess { meta ->
                    _control.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
                    val message = if (meta != null) {
                        "Google Drive bağlandı. Mevcut yedek bulundu."
                    } else {
                        "Google Drive bağlandı."
                    }
                    _effects.send(YekunUiEffect.ShowMessage(message))
                }
                .onFailure { err ->
                    _control.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
                    _effects.send(
                        YekunUiEffect.ShowMessage(
                            "Google izni alındı, ancak Drive'a erişilemedi: " +
                                driveUserMessage(err, "bağlantı doğrulanamadı.")
                        )
                    )
                }
        }
    }

    private fun disconnectDrive() {
        viewModelScope.launch {
            runCatching { backupRepository.clearDriveState() }
                .onSuccess {
                    _control.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
                    _effects.send(YekunUiEffect.ShowMessage("Google Drive bağlantısı kesildi."))
                }
                .onFailure {
                    _control.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
                    _effects.send(
                        YekunUiEffect.ShowMessage(
                            "Drive bağlantısı temizlenemedi. Lütfen tekrar deneyin."
                        )
                    )
                }
        }
    }

    private fun driveAuthFailed(message: String) {
        _control.update { it.copy(isDriveBusy = false, driveBusyMessage = null) }
        emitEffect(YekunUiEffect.ShowMessage(message))
    }

    private fun confirmRestore(mode: BackupRestoreMode) {
        val payload = _control.value.pendingRestorePayload
        if (payload == null) {
            clearPendingRestore()
            return
        }
        viewModelScope.launch {
            backupRepository
                .restore(
                    payload = payload,
                    mode = mode,
                    applySettings = mode == BackupRestoreMode.REPLACE_ALL
                )
                .onSuccess { result ->
                    _control.update {
                        it.copy(
                            pendingRestorePayload = null,
                            pendingRestorePreview = null,
                            pendingRestoreSource = null,
                            pulseTick = it.pulseTick + 1
                        )
                    }
                    _effects.send(YekunUiEffect.HapticConfirm)
                    val message = when (result.mode) {
                        BackupRestoreMode.REPLACE_ALL ->
                            "${result.insertedTransactions} işlem geri yüklendi."
                        BackupRestoreMode.MERGE_MISSING ->
                            "${result.insertedTransactions} işlem geri yüklendi, " +
                                "${result.skippedTransactions} mevcut kayıt atlandı."
                    }
                    _effects.send(YekunUiEffect.ShowMessage(message))
                    result.warning?.let { warning ->
                        _effects.send(YekunUiEffect.ShowMessage(warning))
                    }
                }
                .onFailure {
                    clearPendingRestore()
                    _effects.send(
                        YekunUiEffect.ShowMessage(
                            "Geri yükleme başarısız oldu. Lütfen tekrar deneyin."
                        )
                    )
                }
        }
    }

    private fun clearPendingRestore() {
        _control.update {
            it.copy(
                pendingRestorePayload = null,
                pendingRestorePreview = null,
                pendingRestoreSource = null
            )
        }
    }

    private fun checkForUpdates(manual: Boolean) {
        if (updateCheckJob?.isActive == true) return
        updateCheckJob = viewModelScope.launch {
            _updateSession.update { it.copy(phase = UpdatePhase.CHECKING, errorMessage = null) }
            val result = updateRepository.checkForUpdate()
            result.fold(
                onSuccess = { release ->
                    if (release == null) {
                        _updateSession.update {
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
                        _updateSession.update {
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
                    _updateSession.update {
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

    private fun downloadAndInstallUpdate() {
        val release = _updateSession.value.release ?: return
        if (updateDownloadJob?.isActive == true) return
        updateDownloadJob = viewModelScope.launch {
            _updateSession.update {
                it.copy(
                    phase = UpdatePhase.DOWNLOADING,
                    progress = 0f,
                    errorMessage = null
                )
            }
            val result = updateRepository.downloadApk(
                release = release,
                onProgress = { downloaded, total ->
                    if (total > 0L) {
                        val fraction = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        _updateSession.update { it.copy(progress = fraction) }
                    }
                },
                onVerifying = {
                    // K-25: indirme bittikten sonra SHA-256/APK kimlik doğrulaması sürerken
                    // kullanıcıya "doğrulanıyor" durumu gerçekten gösterilir.
                    _updateSession.update {
                        it.copy(phase = UpdatePhase.VERIFYING, progress = 1f)
                    }
                }
            )
            result.fold(
                onSuccess = { file ->
                    _updateSession.update {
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
                    _updateSession.update {
                        it.copy(
                            phase = UpdatePhase.ERROR,
                            errorMessage = error.message ?: "Güncelleme indirilemedi."
                        )
                    }
                }
            )
        }
    }

    private fun cancelUpdateDownload() {
        val job = updateDownloadJob ?: return
        if (!job.isActive) return
        updateDownloadJob = null
        job.cancel()
        _updateSession.update {
            it.copy(
                phase = if (it.release != null) UpdatePhase.AVAILABLE else UpdatePhase.IDLE,
                progress = 0f,
                errorMessage = null,
                downloadedApkPath = null
            )
        }
    }

    private fun installDownloadedUpdate() {
        val path = _updateSession.value.downloadedApkPath
        if (path == null) {
            emitEffect(YekunUiEffect.ShowMessage("İndirilmiş güncelleme bulunamadı."))
            return
        }
        val file = File(path)
        if (!file.isFile) {
            _updateSession.update {
                it.copy(
                    phase = UpdatePhase.ERROR,
                    errorMessage = "İndirilen güncelleme dosyası bulunamadı."
                )
            }
            return
        }
        viewModelScope.launch { launchInstall(file) }
    }

    private fun dismissUpdateBanner() {
        val release = _updateSession.value.release ?: return
        launchPersist("Güncelleme tercihi kaydedilemedi.") {
            updateRepository.setDismissedVersionCode(release.versionCode)
        }
    }

    private suspend fun launchInstall(apkFile: File) {
        if (!updateRepository.canRequestPackageInstalls()) {
            _effects.send(YekunUiEffect.OpenInstallPermissionSettings)
            _effects.send(
                YekunUiEffect.ShowMessage(
                    "Kurmak için bilinmeyen kaynaklardan yükleme iznini açın."
                )
            )
            return
        }
        _effects.send(YekunUiEffect.InstallUpdate(apkFile.absolutePath))
    }

    private fun updateConverter(
        transform: (CurrencyConverterUiState) -> CurrencyConverterUiState
    ) {
        _control.update { it.copy(currencyConverter = transform(it.currencyConverter)) }
    }

    /** Önce önbellek gösterilir; yoksa veya eskiyse kurlar ağdan yenilenir. */
    private fun openCurrencyConverter() {
        val from = state.value.settings.currency.name
        updateConverter {
            CurrencyConverterUiState(
                visible = true,
                amountInput = CurrencyConverter.initialAmount(_control.value.rawInput),
                fromCode = from,
                toCode = CurrencyConverter.defaultTarget(from),
                isRefreshing = true
            )
        }
        exchangeRatesJob?.cancel()
        exchangeRatesJob = viewModelScope.launch {
            val cached = exchangeRateRepository.cachedRates()
            if (cached != null) {
                updateConverter {
                    it.copy(rates = cached.rates, fetchedAtMillis = cached.fetchedAtMillis)
                }
            }
            if (exchangeRateRepository.isStale(cached)) {
                fetchExchangeRates()
            } else {
                updateConverter { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun refreshExchangeRates() {
        if (exchangeRatesJob?.isActive == true) return
        exchangeRatesJob = viewModelScope.launch { fetchExchangeRates() }
    }

    private suspend fun fetchExchangeRates() {
        updateConverter { it.copy(isRefreshing = true, errorMessage = null) }
        exchangeRateRepository.refresh()
            .onSuccess { fresh ->
                updateConverter {
                    it.copy(
                        rates = fresh.rates,
                        fetchedAtMillis = fresh.fetchedAtMillis,
                        isRefreshing = false,
                        transferError = null
                    )
                }
            }
            .onFailure { error ->
                val offline = error is IOException
                updateConverter {
                    it.copy(
                        isRefreshing = false,
                        errorMessage = if (offline) {
                            "Çevrimdışı: son bilinen kurlar"
                        } else {
                            "Kurlar güncellenemedi; son bilinen kurlar gösteriliyor."
                        }
                    )
                }
            }
    }

    private fun transferConvertedAmount() {
        val converter = _control.value.currencyConverter
        val appCurrency = state.value.settings.currency
        if (converter.toCode != appCurrency.name) {
            updateConverter {
                it.copy(
                    transferError = "Tutara aktarmak için hedef birimi " +
                        "${appCurrency.symbol} seçin."
                )
            }
            return
        }
        val amount = CurrencyConverter.parseAmount(converter.amountInput) ?: return
        val result = CurrencyConverter.convert(
            amount = amount,
            from = converter.fromCode,
            to = converter.toCode,
            rates = converter.rates
        ) ?: return
        val rawInput = CurrencyConverter.toRawInput(result)
        val error = when {
            rawInput == null -> "Tutar hesap makinesi sınırını aşıyor."
            TurkishCurrencyFormatter.parseToKurus(rawInput) <= 0L -> "Tutar sıfırdan büyük olmalı."
            else -> null
        }
        if (rawInput == null || error != null) {
            updateConverter { it.copy(transferError = error) }
            return
        }
        exchangeRatesJob?.cancel()
        _control.update {
            it.copy(rawInput = rawInput, currencyConverter = CurrencyConverterUiState())
        }
        emitEffect(YekunUiEffect.HapticConfirm)
    }

    private fun closeCurrencyConverter() {
        exchangeRatesJob?.cancel()
        updateConverter { CurrencyConverterUiState() }
    }

    private fun emitEffect(effect: YekunUiEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    /** Survives configuration changes (activity recreation) while the ViewModel lives. */
    fun setPendingDriveAction(action: DrivePendingAction?, isRetry: Boolean) {
        pendingDriveAction = action
        pendingDriveIsRetry = isRetry
    }

    fun consumePendingDriveAction(): Pair<DrivePendingAction?, Boolean> {
        val action = pendingDriveAction
        val isRetry = pendingDriveIsRetry
        pendingDriveAction = null
        pendingDriveIsRetry = false
        return action to isRetry
    }

    fun setPendingSafContent(content: String?) {
        pendingSafContent = content
    }

    fun takePendingSafContent(): String? {
        val content = pendingSafContent
        pendingSafContent = null
        return content
    }

    private fun launchPersist(message: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure {
                _effects.send(
                    YekunUiEffect.ShowMessage(message)
                )
            }
        }
    }

    class Factory(
        private val repository: YekunRepository,
        private val backupRepository: BackupRepository,
        private val updateRepository: UpdateRepository,
        private val exchangeRateRepository: ExchangeRateRepository,
        private val clearLocalArtifacts: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YekunViewModel(
                repository,
                backupRepository,
                updateRepository,
                exchangeRateRepository,
                clearLocalArtifacts = clearLocalArtifacts
            ) as T
        }
    }
}
