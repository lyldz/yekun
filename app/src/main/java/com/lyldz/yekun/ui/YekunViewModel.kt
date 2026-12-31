package com.lyldz.yekun.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lyldz.yekun.data.YekunRepository
import com.lyldz.yekun.data.backup.BackupRepository
import com.lyldz.yekun.data.currency.ExchangeRateRepository
import com.lyldz.yekun.data.update.UpdateRepository
import com.lyldz.yekun.domain.HistoryFilter
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class YekunViewModel(
    private val repository: YekunRepository,
    backupRepository: BackupRepository,
    updateRepository: UpdateRepository,
    exchangeRateRepository: ExchangeRateRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) : ViewModel() {

    private val _control = MutableStateFlow(
        LocalDate.now(clock).let { date ->
            LocalUiControl(
                selectedMonthKey = PeriodHelper.monthKeyOf(date),
                currentDate = date
            )
        }
    )

    private val _effects = Channel<YekunUiEffect>(Channel.BUFFERED)
    val effects: Flow<YekunUiEffect> = _effects.receiveAsFlow()

    private val updateController = UpdateController(
        repository = updateRepository,
        scope = viewModelScope,
        emitEffect = ::emitEffect
    )

    private val backupController = BackupController(
        backupRepository = backupRepository,
        clock = clock,
        scope = viewModelScope,
        emitEffect = ::emitEffect,
        onRestoreSucceeded = { _control.update { it.copy(pulseTick = it.pulseTick + 1) } }
    )

    private val currencyConverterController = CurrencyConverterController(
        exchangeRateRepository = exchangeRateRepository,
        scope = viewModelScope,
        appCurrencyProvider = { state.value.settings.currency },
        onTransferRawInput = { rawInput -> _control.update { it.copy(rawInput = rawInput) } },
        emitEffect = ::emitEffect
    )

    /** Yalnızca defter projeksiyonunu etkileyen alanlar; giriş/diyalog değişimlerinde yeniden hesaplanmaz. */
    private val ledgerQuery: Flow<LedgerQuery> = _control
        .map { it.toLedgerQuery() }
        .distinctUntilChanged()

    private val baseState: Flow<YekunUiState> = combine(
        repository.allTransactions,
        repository.allTags,
        repository.settings,
        ledgerQuery
    ) { transactions, tags, settings, query ->
        LedgerUiProjection.project(transactions, tags, settings, query)
    }

    val state: StateFlow<YekunUiState> = combine(
        baseState,
        _control,
        backupController.state,
        currencyConverterController.state,
        updateController.state
    ) { base, ctrl, backup, converter, update ->
        base.copy(
            inputType = ctrl.inputType,
            rawInput = ctrl.rawInput,
            draftNote = ctrl.draftNote,
            draftDate = ctrl.draftDate,
            showReportSheet = ctrl.showReportSheet,
            showHistorySheet = ctrl.showHistorySheet,
            showSettingsScreen = ctrl.showSettingsScreen,
            showAddTagDialog = ctrl.showAddTagDialog,
            editingTag = ctrl.editingTag,
            editingTransaction = ctrl.editingTransaction,
            showQuickSalaryDialog = ctrl.showQuickSalaryDialog,
            showPeriodSummaryDialog = ctrl.showPeriodSummaryDialog,
            pulseTick = ctrl.pulseTick,
            driveBackupState = backup.driveBackupState,
            isDriveBusy = backup.isDriveBusy,
            driveBusyMessage = backup.driveBusyMessage,
            pendingRestorePayload = backup.pendingRestorePayload,
            pendingRestorePreview = backup.pendingRestorePreview,
            pendingRestoreSource = backup.pendingRestoreSource,
            currencyConverter = converter,
            update = update
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = initialState()
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultTags()
        }
        updateController.checkOnStartupIfEnabled()
    }

    fun onEvent(event: YekunUiEvent) {
        when (event) {
            YekunUiEvent.RefreshCurrentDate -> {
                val now = LocalDate.now(clock)
                _control.update { if (it.currentDate == now) it else it.copy(currentDate = now) }
            }

            is YekunUiEvent.DigitPressed ->
                _control.update { it.copy(rawInput = TurkishCurrencyFormatter.appendDigit(it.rawInput, event.digit)) }

            YekunUiEvent.CommaPressed ->
                _control.update { it.copy(rawInput = TurkishCurrencyFormatter.appendComma(it.rawInput)) }

            YekunUiEvent.BackspacePressed ->
                _control.update { it.copy(rawInput = TurkishCurrencyFormatter.backspace(it.rawInput)) }

            YekunUiEvent.ClearInput ->
                _control.update { it.copy(rawInput = "") }

            is YekunUiEvent.SetDraftNote ->
                _control.update { it.copy(draftNote = event.note.take(200)) }

            is YekunUiEvent.SetDraftDate ->
                _control.update { it.copy(draftDate = event.date) }

            is YekunUiEvent.InputTypeChanged ->
                _control.update { it.copy(inputType = event.type) }

            is YekunUiEvent.TagSelected ->
                _control.update {
                    if (it.inputType == TransactionType.INCOME) {
                        it.copy(selectedIncomeTagId = event.tagId)
                    } else {
                        it.copy(selectedExpenseTagId = event.tagId)
                    }
                }

            YekunUiEvent.SubmitTransaction -> submitCurrentTransaction()

            is YekunUiEvent.SelectMonth ->
                _control.update {
                    it.copy(
                        selectedMonthKey = event.monthKey,
                        historyFilter = HistoryFilter.ACTIVE_MONTH,
                        draftDate = null
                    )
                }

            is YekunUiEvent.SelectHistoryFilter ->
                _control.update { it.copy(historyFilter = event.filter) }

            is YekunUiEvent.FilterHistoryByTag ->
                _control.update {
                    it.copy(
                        historyTagFilter = event.filter,
                        showReportSheet = if (event.filter != null) false else it.showReportSheet,
                        showHistorySheet = if (event.filter != null) true else it.showHistorySheet
                    )
                }

            is YekunUiEvent.SetHistorySearchQuery ->
                _control.update { it.copy(historySearchQuery = event.query) }

            is YekunUiEvent.SetHistorySheetVisible ->
                _control.update {
                    it.copy(
                        showHistorySheet = event.visible,
                        historySearchQuery = if (!event.visible) "" else it.historySearchQuery
                    )
                }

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
                viewModelScope.launch { repository.setThemeMode(event.mode) }

            is YekunUiEvent.SetGlowEnabled ->
                viewModelScope.launch { repository.setGlowEnabled(event.enabled) }

            is YekunUiEvent.SetCurrency ->
                viewModelScope.launch { repository.setCurrency(event.currency) }

            is YekunUiEvent.SetHapticsEnabled ->
                viewModelScope.launch { repository.setHapticsEnabled(event.enabled) }

            YekunUiEvent.CheckForUpdates -> updateController.checkForUpdates(manual = true)
            YekunUiEvent.DownloadAndInstallUpdate -> updateController.downloadAndInstallUpdate()
            YekunUiEvent.CancelUpdateDownload -> updateController.cancelUpdateDownload()
            YekunUiEvent.InstallDownloadedUpdate -> updateController.installDownloadedUpdate()
            YekunUiEvent.DismissUpdateBanner -> updateController.dismissUpdateBanner()
            is YekunUiEvent.SetAutoUpdateCheckEnabled ->
                updateController.setAutoCheckEnabled(event.enabled)
            is YekunUiEvent.SetReleaseNotesDialogVisible ->
                updateController.setReleaseNotesDialogVisible(event.visible)

            YekunUiEvent.RequestExportCsv -> exportCsv()
            YekunUiEvent.ResetAllData -> resetAllData()
            YekunUiEvent.RequestSafBackupSave -> backupController.requestSafBackupSave()
            is YekunUiEvent.SafBackupFileSelected ->
                backupController.previewRestore(event.jsonText, source = "Dosya")
            is YekunUiEvent.DriveBackupWithToken ->
                backupController.backupToDrive(event.accessToken, event.isRetry)
            is YekunUiEvent.DriveRestoreWithToken ->
                backupController.restoreFromDrive(event.accessToken, event.isRetry)
            is YekunUiEvent.DriveConnected -> backupController.connectDrive(event.accessToken)
            YekunUiEvent.DriveDisconnected -> backupController.disconnectDrive()
            is YekunUiEvent.DriveAuthFailed -> backupController.driveAuthFailed(event.message)
            is YekunUiEvent.SetDriveBusy ->
                backupController.setDriveBusy(event.busy, event.message)
            is YekunUiEvent.ConfirmRestore -> backupController.confirmRestore(event.mode)
            YekunUiEvent.CancelRestore -> backupController.cancelRestore()

            YekunUiEvent.OpenCurrencyConverter ->
                currencyConverterController.open(_control.value.rawInput)
            is YekunUiEvent.SetConverterAmount ->
                currencyConverterController.setAmount(event.amount)
            is YekunUiEvent.SetConverterFrom ->
                currencyConverterController.setFrom(event.code)
            is YekunUiEvent.SetConverterTo ->
                currencyConverterController.setTo(event.code)
            YekunUiEvent.SwapConverterCurrencies ->
                currencyConverterController.swap()
            YekunUiEvent.RefreshExchangeRates -> currencyConverterController.refresh()
            YekunUiEvent.TransferConvertedAmount -> currencyConverterController.transfer()
            YekunUiEvent.CloseCurrencyConverter -> currencyConverterController.close()
        }
    }

    private fun initialState(): YekunUiState {
        val now = LocalDate.now(clock)
        val month = YearMonth.from(now)
        val monthKey = PeriodHelper.monthKeyOf(month)
        return YekunUiState(
            today = now,
            selectedMonthKey = monthKey,
            activeMonthPillLabel = PeriodHelper.activeMonthPillLabel(monthKey, now),
            lastTwelveMonthKeys = PeriodHelper.lastTwelveMonthKeys(month)
        )
    }

    private fun submitCurrentTransaction() {
        val control = _control.value
        val snapshot = state.value
        val kurus = TurkishCurrencyFormatter.parseToKurus(control.rawInput)
        if (kurus <= 0L) {
            emitEffect(YekunUiEffect.ShowMessage("Kaydetmek için tutar girin."))
            return
        }

        val draftDate = control.draftDate
        val timestamp = if (draftDate != null) {
            val nowTime = LocalDateTime.now(clock).toLocalTime()
            draftDate.atTime(nowTime).atZone(clock.zone).toInstant().toEpochMilli()
        } else {
            resolveTimestampForMonth(control.selectedMonthKey)
        }
        val monthKey = if (draftDate != null) {
            PeriodHelper.monthKeyOf(draftDate)
        } else {
            control.selectedMonthKey
        }
        val note = control.draftNote.trim()
        val chosenTag = if (control.inputType == TransactionType.INCOME) {
            val selectedIncome = control.selectedIncomeTagId?.let { id ->
                snapshot.incomeTags.firstOrNull { it.id == id }
                    ?: snapshot.tags.firstOrNull { it.id == id }
            }
            selectedIncome ?: snapshot.incomeTags.firstOrNull()
        } else {
            val selectedExpense = control.selectedExpenseTagId?.let { id ->
                snapshot.tags.firstOrNull { it.id == id }
            }
            selectedExpense ?: snapshot.tags.firstOrNull()
        }

        viewModelScope.launch {
            repository.addTransaction(
                type = control.inputType,
                amountKurus = kurus,
                tag = chosenTag,
                note = note,
                timestampMillis = timestamp,
                monthKey = monthKey
            )
            if (snapshot.showQuickStartHint) {
                repository.setQuickStartDismissed(true)
            }
            _control.update {
                it.copy(
                    rawInput = "",
                    draftNote = "",
                    draftDate = null,
                    pulseTick = it.pulseTick + 1
                )
            }
            emitEffect(YekunUiEffect.HapticConfirm)
            val label = if (control.inputType == TransactionType.INCOME) "Gelir" else "Gider"
            val formatted = TurkishCurrencyFormatter.formatKurus(kurus, snapshot.settings.currency.symbol)
            emitEffect(YekunUiEffect.ShowMessage("$label kaydedildi: $formatted"))
        }
    }

    private fun submitQuickSalary(rawAmount: String) {
        val kurus = TurkishCurrencyFormatter.parseToKurus(rawAmount)
        if (kurus <= 0L) {
            emitEffect(YekunUiEffect.ShowMessage("Geçerli bir maaş tutarı girin."))
            return
        }
        val snapshot = state.value
        val selectedMonthKey = _control.value.selectedMonthKey
        val timestamp = resolveTimestampForMonth(selectedMonthKey)

        viewModelScope.launch {
            repository.addTransaction(
                type = TransactionType.INCOME,
                amountKurus = kurus,
                tag = Tag(id = 0L, name = "Maaş", colorHex = 0xFF18E299L),
                note = "Aylık maaş",
                timestampMillis = timestamp,
                monthKey = selectedMonthKey
            )
            repository.setQuickStartDismissed(true)
            _control.update {
                it.copy(
                    showQuickSalaryDialog = false,
                    pulseTick = it.pulseTick + 1
                )
            }
            emitEffect(YekunUiEffect.HapticConfirm)
            val formatted = TurkishCurrencyFormatter.formatKurus(kurus, snapshot.settings.currency.symbol)
            emitEffect(YekunUiEffect.ShowMessage("Maaş eklendi: $formatted"))
        }
    }

    private fun resolveTimestampForMonth(monthKey: String): Long {
        val selected = PeriodHelper.parseYearMonth(monthKey)
        val today = LocalDate.now(clock)
        val currentYearMonth = YearMonth.from(today)
        return if (selected == currentYearMonth) {
            clock.millis()
        } else {
            val nowTime = LocalDateTime.now(clock).toLocalTime()
            val clampedDay = today.dayOfMonth.coerceAtMost(selected.lengthOfMonth())
            selected.atDay(clampedDay).atTime(nowTime).atZone(clock.zone).toInstant().toEpochMilli()
        }
    }

    private fun addCustomTag(name: String, colorHex: Long?) {
        viewModelScope.launch {
            repository.addTag(name, colorHex)
                .onSuccess { created ->
                    _control.update {
                        it.copy(
                            showAddTagDialog = false,
                            selectedExpenseTagId = if (it.inputType == TransactionType.EXPENSE) {
                                created.id
                            } else {
                                it.selectedExpenseTagId
                            },
                            selectedIncomeTagId = if (it.inputType == TransactionType.INCOME) {
                                created.id
                            } else {
                                it.selectedIncomeTagId
                            }
                        )
                    }
                    emitEffect(YekunUiEffect.ShowMessage("\"${created.name}\" etiketi eklendi."))
                }
                .onFailure { err ->
                    emitEffect(YekunUiEffect.ShowMessage(err.message ?: "Etiket eklenemedi."))
                }
        }
    }

    private fun renameTag(tagId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameTag(tagId, newName)
                .onSuccess {
                    _control.update { it.copy(editingTag = null) }
                    emitEffect(YekunUiEffect.ShowMessage("Etiket güncellendi."))
                }
                .onFailure { err ->
                    emitEffect(YekunUiEffect.ShowMessage(err.message ?: "Etiket güncellenemedi."))
                }
        }
    }

    private fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
            _control.update {
                it.copy(
                    editingTag = null,
                    selectedExpenseTagId = if (it.selectedExpenseTagId == tagId) null else it.selectedExpenseTagId,
                    selectedIncomeTagId = if (it.selectedIncomeTagId == tagId) null else it.selectedIncomeTagId,
                    historyTagFilter = if (it.historyTagFilter?.tagId == tagId) null else it.historyTagFilter
                )
            }
            emitEffect(YekunUiEffect.HapticDelete)
            emitEffect(YekunUiEffect.ShowMessage("Etiket silindi."))
        }
    }

    private fun updateTransaction(event: YekunUiEvent.UpdateTransaction) {
        val kurus = TurkishCurrencyFormatter.parseToKurus(event.rawAmount)
        if (kurus <= 0L) {
            emitEffect(YekunUiEffect.ShowMessage("Tutar sıfırdan büyük olmalı."))
            return
        }
        val tag = event.tagId?.let { id -> state.value.tags.firstOrNull { it.id == id } }
        val resolvedTagName = tag?.name ?: event.original.tagName
        val updatedTimestamp = event.timestampMillis
        val updatedMonthKey = PeriodHelper.monthKeyOf(updatedTimestamp, clock.zone)
        val updated = event.original.copy(
            type = event.type,
            amountKurus = kurus,
            tagId = tag?.id,
            tagName = resolvedTagName,
            note = event.note.trim(),
            timestampMillis = updatedTimestamp,
            monthKey = updatedMonthKey
        )
        viewModelScope.launch {
            repository.updateTransaction(updated)
            _control.update {
                it.copy(
                    editingTransaction = null,
                    pulseTick = it.pulseTick + 1
                )
            }
            emitEffect(YekunUiEffect.HapticConfirm)
            emitEffect(YekunUiEffect.ShowMessage("İşlem güncellendi."))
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
            emitEffect(YekunUiEffect.HapticDelete)
            emitEffect(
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
            emitEffect(YekunUiEffect.ShowMessage("Kayıt geri alındı."))
        }
    }

    private fun exportCsv() {
        val snapshot = state.value
        val dateStr = LocalDate.now(clock).format(DateTimeFormatter.ISO_LOCAL_DATE)
        viewModelScope.launch {
            val csv = repository.exportCsv(
                currencySymbol = snapshot.settings.currency.symbol,
                transactionsOverride = null
            )
            val fileName = "yekun_tum_islemler_${dateStr}.csv"
            emitEffect(YekunUiEffect.ShareCsv(fileName = fileName, content = csv))
        }
    }

    private fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            backupController.reset()
            currencyConverterController.close()
            val now = LocalDate.now(clock)
            _control.update {
                LocalUiControl(
                    selectedMonthKey = PeriodHelper.monthKeyOf(now),
                    currentDate = now,
                    pulseTick = it.pulseTick + 1
                )
            }
            emitEffect(YekunUiEffect.HapticDelete)
            emitEffect(YekunUiEffect.ShowMessage("Tüm veriler sıfırlandı."))
        }
    }

    private fun emitEffect(effect: YekunUiEffect) {
        if (_effects.trySend(effect).isFailure) {
            viewModelScope.launch { _effects.send(effect) }
        }
    }

    class Factory(
        private val repository: YekunRepository,
        private val backupRepository: BackupRepository,
        private val updateRepository: UpdateRepository,
        private val exchangeRateRepository: ExchangeRateRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YekunViewModel(
                repository,
                backupRepository,
                updateRepository,
                exchangeRateRepository
            ) as T
        }
    }
}
