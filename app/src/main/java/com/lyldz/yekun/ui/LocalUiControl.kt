package com.lyldz.yekun.ui

import com.lyldz.yekun.domain.HistoryFilter
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import java.time.LocalDate

internal data class LocalUiControl(
    val selectedMonthKey: String,
    val currentDate: LocalDate,
    val inputType: TransactionType = TransactionType.EXPENSE,
    val rawInput: String = "",
    val draftNote: String = "",
    val draftDate: LocalDate? = null,
    val selectedExpenseTagId: Long? = null,
    val selectedIncomeTagId: Long? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ACTIVE_MONTH,
    val historyTagFilter: HistoryTagFilter? = null,
    val historySearchQuery: String = "",
    val showHistorySheet: Boolean = false,
    val showReportSheet: Boolean = false,
    val showSettingsScreen: Boolean = false,
    val showAddTagDialog: Boolean = false,
    val editingTag: Tag? = null,
    val editingTransaction: Transaction? = null,
    val showQuickSalaryDialog: Boolean = false,
    val showPeriodSummaryDialog: Boolean = false,
    val pulseTick: Int = 0
)

/** Yalnızca defter projeksiyonunu etkileyen kontrol alanları. */
internal data class LedgerQuery(
    val selectedMonthKey: String,
    val currentDate: LocalDate,
    val selectedExpenseTagId: Long?,
    val selectedIncomeTagId: Long?,
    val historyFilter: HistoryFilter,
    val historyTagFilter: HistoryTagFilter?,
    val historySearchQuery: String = ""
)

internal fun LocalUiControl.toLedgerQuery(): LedgerQuery = LedgerQuery(
    selectedMonthKey = selectedMonthKey,
    currentDate = currentDate,
    selectedExpenseTagId = selectedExpenseTagId,
    selectedIncomeTagId = selectedIncomeTagId,
    historyFilter = historyFilter,
    historyTagFilter = historyTagFilter,
    historySearchQuery = historySearchQuery
)
