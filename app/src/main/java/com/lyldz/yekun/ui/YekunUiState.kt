package com.lyldz.yekun.ui

import androidx.compose.runtime.Immutable
import com.lyldz.yekun.data.backup.BackupPreview
import com.lyldz.yekun.data.backup.BackupRestoreMode
import com.lyldz.yekun.data.backup.DriveBackupState
import com.lyldz.yekun.data.backup.YekunBackupPayload
import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.BalanceStatus
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.DayGroup
import com.lyldz.yekun.domain.HistoryFilter
import com.lyldz.yekun.domain.MonthSummary
import com.lyldz.yekun.domain.PeriodMeta
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.TagBreakdown
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.UserSettings
import java.math.BigDecimal
import java.time.LocalDate

enum class DrivePendingAction {
    CONNECT,
    BACKUP,
    RESTORE
}

@Immutable
data class CurrencyConverterUiState(
    val visible: Boolean = false,
    val amountInput: String = "1",
    val fromCode: String = "TRY",
    val toCode: String = "USD",
    val rates: Map<String, BigDecimal> = emptyMap(),
    val fetchedAtMillis: Long = 0L,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val transferError: String? = null
)

@Immutable
data class HistoryTagFilter(
    val tagId: Long?,
    val tagName: String
)

@Immutable
data class YekunUiState(
    val settings: UserSettings = UserSettings(),
    val today: LocalDate = LocalDate.now(),
    val selectedMonthKey: String = "",
    val activeMonthPillLabel: String = "",
    val lastTwelveMonthKeys: List<String> = emptyList(),
    val twelveMonthSummaries: List<MonthSummary> = emptyList(),
    val activeMonthSummary: MonthSummary = MonthSummary("", 0L, 0L, 0),
    val reportPeriodSummary: MonthSummary = MonthSummary("", 0L, 0L, 0),
    val balanceStatus: BalanceStatus = BalanceStatus.HEALTHY,
    val reportBalanceStatus: BalanceStatus = BalanceStatus.HEALTHY,
    val inputType: TransactionType = TransactionType.EXPENSE,
    val rawInput: String = "",
    val draftNote: String = "",
    val draftDate: LocalDate? = null,
    val tags: List<Tag> = emptyList(),
    val incomeTags: List<Tag> = emptyList(),
    val selectedTagId: Long? = null,
    val selectedIncomeTagId: Long? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ACTIVE_MONTH,
    val historyTagFilter: HistoryTagFilter? = null,
    val historySearchQuery: String = "",
    val historyPeriodMeta: PeriodMeta = PeriodMeta("", "", 0),
    val historyIncomeKurus: Long = 0L,
    val historyExpenseKurus: Long = 0L,
    val dayGroups: List<DayGroup> = emptyList(),
    val reportTagBreakdown: List<TagBreakdown> = emptyList(),
    val reportPeriodTransactions: List<Transaction> = emptyList(),
    val totalTransactionCount: Int = 0,
    val showQuickStartHint: Boolean = false,
    val showReportSheet: Boolean = false,
    val showHistorySheet: Boolean = false,
    val showSettingsScreen: Boolean = false,
    val showAddTagDialog: Boolean = false,
    val editingTag: Tag? = null,
    val editingTransaction: Transaction? = null,
    val showQuickSalaryDialog: Boolean = false,
    val showPeriodSummaryDialog: Boolean = false,
    val pulseTick: Int = 0,
    val driveBackupState: DriveBackupState = DriveBackupState(),
    val isDriveBusy: Boolean = false,
    val driveBusyMessage: String? = null,
    val pendingRestorePayload: YekunBackupPayload? = null,
    val pendingRestorePreview: BackupPreview? = null,
    val pendingRestoreSource: String? = null,
    val update: UpdateUiState = UpdateUiState(),
    val currencyConverter: CurrencyConverterUiState = CurrencyConverterUiState(),
    val isReady: Boolean = false
) {
    val selectedTag: Tag?
        get() = tags.firstOrNull { it.id == selectedTagId } ?: tags.firstOrNull()

    val selectedIncomeTag: Tag?
        get() = incomeTags.firstOrNull { it.id == selectedIncomeTagId }
            ?: tags.firstOrNull { it.id == selectedIncomeTagId }
            ?: incomeTags.firstOrNull()

    val activeTags: List<Tag>
        get() = if (inputType == TransactionType.INCOME) incomeTags else tags

    val activeSelectedTagId: Long?
        get() = if (inputType == TransactionType.INCOME) selectedIncomeTagId else selectedTagId

    val showCurrencyConverter: Boolean
        get() = currencyConverter.visible

    val historyTagFilterName: String?
        get() = historyTagFilter?.let { filter ->
            if (filter.tagId != null) {
                tags.firstOrNull { it.id == filter.tagId }?.name ?: filter.tagName
            } else {
                filter.tagName
            }
        }
}

sealed interface YekunUiEvent {
    data object RefreshCurrentDate : YekunUiEvent
    data class DigitPressed(val digit: Char) : YekunUiEvent
    data object CommaPressed : YekunUiEvent
    data object BackspacePressed : YekunUiEvent
    data object ClearInput : YekunUiEvent
    data class SetDraftNote(val note: String) : YekunUiEvent
    data class SetDraftDate(val date: LocalDate?) : YekunUiEvent
    data class InputTypeChanged(val type: TransactionType) : YekunUiEvent
    data class TagSelected(val tagId: Long) : YekunUiEvent
    data object SubmitTransaction : YekunUiEvent

    data class SelectMonth(val monthKey: String) : YekunUiEvent
    data class SelectHistoryFilter(val filter: HistoryFilter) : YekunUiEvent
    data class FilterHistoryByTag(val filter: HistoryTagFilter?) : YekunUiEvent
    data class SetHistorySearchQuery(val query: String) : YekunUiEvent

    data class SetHistorySheetVisible(val visible: Boolean) : YekunUiEvent
    data class SetReportSheetVisible(val visible: Boolean) : YekunUiEvent
    data class SetSettingsVisible(val visible: Boolean) : YekunUiEvent
    data class SetAddTagDialogVisible(val visible: Boolean) : YekunUiEvent
    data class SetEditingTag(val tag: Tag?) : YekunUiEvent
    data class SetEditingTransaction(val transaction: Transaction?) : YekunUiEvent
    data class SetQuickSalaryDialogVisible(val visible: Boolean) : YekunUiEvent
    data class SetPeriodSummaryDialogVisible(val visible: Boolean) : YekunUiEvent
    data object DismissQuickStartHint : YekunUiEvent

    data object OpenCurrencyConverter : YekunUiEvent
    data class SetConverterAmount(val amount: String) : YekunUiEvent
    data class SetConverterFrom(val code: String) : YekunUiEvent
    data class SetConverterTo(val code: String) : YekunUiEvent
    data object SwapConverterCurrencies : YekunUiEvent
    data object RefreshExchangeRates : YekunUiEvent
    data object TransferConvertedAmount : YekunUiEvent
    data object CloseCurrencyConverter : YekunUiEvent

    data class SubmitQuickSalary(val rawAmount: String) : YekunUiEvent
    data class AddCustomTag(val name: String, val colorHex: Long?) : YekunUiEvent
    data class RenameTag(val tagId: Long, val newName: String) : YekunUiEvent
    data class DeleteTag(val tagId: Long) : YekunUiEvent

    data class UpdateTransaction(
        val original: Transaction,
        val type: TransactionType,
        val rawAmount: String,
        val tagId: Long?,
        val note: String,
        val timestampMillis: Long = original.timestampMillis
    ) : YekunUiEvent

    data class DeleteTransaction(val transaction: Transaction) : YekunUiEvent
    data class UndoDelete(val transaction: Transaction) : YekunUiEvent

    data class SetThemeMode(val mode: AppThemeMode) : YekunUiEvent
    data class SetGlowEnabled(val enabled: Boolean) : YekunUiEvent
    data class SetCurrency(val currency: CurrencyOption) : YekunUiEvent
    data class SetHapticsEnabled(val enabled: Boolean) : YekunUiEvent

    data object CheckForUpdates : YekunUiEvent
    data object DownloadAndInstallUpdate : YekunUiEvent
    data object CancelUpdateDownload : YekunUiEvent
    data object InstallDownloadedUpdate : YekunUiEvent
    data object DismissUpdateBanner : YekunUiEvent
    data class SetAutoUpdateCheckEnabled(val enabled: Boolean) : YekunUiEvent
    data class SetReleaseNotesDialogVisible(val visible: Boolean) : YekunUiEvent

    data object RequestExportCsv : YekunUiEvent
    data object ResetAllData : YekunUiEvent

    data object RequestSafBackupSave : YekunUiEvent
    data class SafBackupFileSelected(val jsonText: String) : YekunUiEvent
    data class DriveBackupWithToken(
        val accessToken: String,
        val isRetry: Boolean = false
    ) : YekunUiEvent
    data class DriveRestoreWithToken(
        val accessToken: String,
        val isRetry: Boolean = false
    ) : YekunUiEvent
    data class DriveConnected(val accessToken: String) : YekunUiEvent
    data object DriveDisconnected : YekunUiEvent
    data class DriveAuthFailed(val message: String) : YekunUiEvent
    data class SetDriveBusy(
        val busy: Boolean,
        val message: String? = null
    ) : YekunUiEvent
    data class ConfirmRestore(val mode: BackupRestoreMode) : YekunUiEvent
    data object CancelRestore : YekunUiEvent
}

sealed interface YekunUiEffect {
    data class ShowMessage(val message: String) : YekunUiEffect
    data class ShowUndoDelete(val transaction: Transaction, val message: String) : YekunUiEffect
    data class ShareCsv(val fileName: String, val content: String) : YekunUiEffect
    data class LaunchSafSave(
        val suggestedFileName: String,
        val jsonContent: String
    ) : YekunUiEffect
    data class RequestDriveTokenRefresh(
        val pendingAction: DrivePendingAction
    ) : YekunUiEffect
    data class InstallUpdate(val apkPath: String) : YekunUiEffect
    data object OpenInstallPermissionSettings : YekunUiEffect
    data object HapticConfirm : YekunUiEffect
    data object HapticDelete : YekunUiEffect
}
