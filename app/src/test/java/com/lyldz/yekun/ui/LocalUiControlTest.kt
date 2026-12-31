package com.lyldz.yekun.ui

import com.lyldz.yekun.domain.HistoryFilter
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate

class LocalUiControlTest {

    private val base = LocalUiControl(
        selectedMonthKey = "2026-12",
        currentDate = LocalDate.of(2026, 12, 24)
    )

    @Test
    fun toLedgerQuery_ignoresInputAndTransientUiFields() {
        val changed = base.copy(
            rawInput = "123,45",
            inputType = TransactionType.INCOME,
            showHistorySheet = true,
            showReportSheet = true,
            showSettingsScreen = true,
            showAddTagDialog = true,
            editingTag = Tag(id = 1L, name = "Market", colorHex = 0xFF34D399L),
            editingTransaction = Transaction(
                id = 1L,
                type = TransactionType.EXPENSE,
                amountKurus = 1000L,
                tagId = 1L,
                tagName = "Market",
                timestampMillis = 1L,
                monthKey = "2026-12"
            ),
            showQuickSalaryDialog = true,
            showPeriodSummaryDialog = true,
            pulseTick = 7
        )

        assertEquals(base.toLedgerQuery(), changed.toLedgerQuery())
    }

    @Test
    fun toLedgerQuery_reflectsEveryLedgerAffectingField() {
        assertNotEquals(base.toLedgerQuery(), base.copy(selectedMonthKey = "2026-11").toLedgerQuery())
        assertNotEquals(base.toLedgerQuery(), base.copy(currentDate = LocalDate.of(2026, 12, 25)).toLedgerQuery())
        assertNotEquals(base.toLedgerQuery(), base.copy(selectedExpenseTagId = 1L).toLedgerQuery())
        assertNotEquals(base.toLedgerQuery(), base.copy(selectedIncomeTagId = -1L).toLedgerQuery())
        assertNotEquals(base.toLedgerQuery(), base.copy(historyFilter = HistoryFilter.ALL_TIME).toLedgerQuery())
        assertNotEquals(
            base.toLedgerQuery(),
            base.copy(historyTagFilter = HistoryTagFilter(tagId = 2L, tagName = "Fatura")).toLedgerQuery()
        )
        assertNotEquals(
            base.toLedgerQuery(),
            base.copy(historySearchQuery = "market").toLedgerQuery()
        )
    }
}
