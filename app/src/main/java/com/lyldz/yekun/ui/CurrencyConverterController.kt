package com.lyldz.yekun.ui

import com.lyldz.yekun.data.currency.ExchangeRateRepository
import com.lyldz.yekun.domain.CurrencyConverter
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Döviz çevirici sayfasının durumu ve kur/çevirme akışı. */
internal class CurrencyConverterController(
    private val exchangeRateRepository: ExchangeRateRepository,
    private val scope: CoroutineScope,
    private val appCurrencyProvider: () -> CurrencyOption,
    private val onTransferRawInput: (String) -> Unit,
    private val emitEffect: (YekunUiEffect) -> Unit
) {

    private val _state = MutableStateFlow(CurrencyConverterUiState())
    val state: StateFlow<CurrencyConverterUiState> = _state.asStateFlow()
    private var exchangeRatesJob: Job? = null
    private var generation: Long = 0L

    /** Önce önbellek gösterilir; yoksa veya eskiyse kurlar ağdan yenilenir. */
    fun open(rawInput: String) {
        val currentGeneration = ++generation
        val from = appCurrencyProvider().name
        _state.value = CurrencyConverterUiState(
            visible = true,
            amountInput = CurrencyConverter.initialAmount(rawInput),
            fromCode = from,
            toCode = CurrencyConverter.defaultTarget(from),
            isRefreshing = true
        )
        exchangeRatesJob?.cancel()
        exchangeRatesJob = scope.launch {
            val cached = exchangeRateRepository.cachedRates()
            if (currentGeneration != generation) return@launch
            if (cached != null) {
                update {
                    it.copy(rates = cached.rates, fetchedAtMillis = cached.fetchedAtMillis)
                }
            }
            if (exchangeRateRepository.isStale(cached)) {
                fetchExchangeRates(currentGeneration)
            } else {
                update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun setAmount(amount: String) {
        if (!_state.value.visible) return
        if (CurrencyConverter.isValidAmountInput(amount)) {
            update { it.copy(amountInput = amount, transferError = null) }
        }
    }

    fun setFrom(code: String) {
        if (!_state.value.visible) return
        update {
            if (code == it.toCode) {
                it.copy(fromCode = code, toCode = it.fromCode, transferError = null)
            } else {
                it.copy(fromCode = code, transferError = null)
            }
        }
    }

    fun setTo(code: String) {
        if (!_state.value.visible) return
        update {
            if (code == it.fromCode) {
                it.copy(toCode = code, fromCode = it.toCode, transferError = null)
            } else {
                it.copy(toCode = code, transferError = null)
            }
        }
    }

    fun swap() {
        if (!_state.value.visible) return
        update { it.copy(fromCode = it.toCode, toCode = it.fromCode, transferError = null) }
    }

    fun refresh() {
        if (!_state.value.visible) return
        if (exchangeRatesJob?.isActive == true) return
        val currentGeneration = generation
        exchangeRatesJob = scope.launch { fetchExchangeRates(currentGeneration) }
    }

    fun transfer() {
        if (!_state.value.visible) return
        val converter = _state.value
        val appCurrency = appCurrencyProvider()
        if (converter.toCode != appCurrency.name) {
            update {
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
            update { it.copy(transferError = error) }
            return
        }
        exchangeRatesJob?.cancel()
        generation += 1L
        _state.value = CurrencyConverterUiState()
        onTransferRawInput(rawInput)
        emitEffect(YekunUiEffect.HapticConfirm)
    }

    fun close() {
        generation += 1L
        exchangeRatesJob?.cancel()
        _state.value = CurrencyConverterUiState()
    }

    private suspend fun fetchExchangeRates(currentGeneration: Long) {
        if (!_state.value.visible || currentGeneration != generation) return
        update { it.copy(isRefreshing = true, errorMessage = null) }
        exchangeRateRepository.refresh()
            .onSuccess { fresh ->
                if (!_state.value.visible || currentGeneration != generation) return@onSuccess
                update {
                    it.copy(
                        rates = fresh.rates,
                        fetchedAtMillis = fresh.fetchedAtMillis,
                        isRefreshing = false,
                        transferError = null
                    )
                }
            }
            .onFailure {
                if (!_state.value.visible || currentGeneration != generation) return@onFailure
                update {
                    it.copy(
                        isRefreshing = false,
                        errorMessage = "Kur bilgisi alınamadı. " +
                            "İnternet bağlantınızı kontrol edip yeniden deneyin."
                    )
                }
            }
    }

    private fun update(transform: (CurrencyConverterUiState) -> CurrencyConverterUiState) {
        _state.update(transform)
    }
}
