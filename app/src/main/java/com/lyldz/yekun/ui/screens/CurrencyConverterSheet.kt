package com.lyldz.yekun.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.domain.Currency
import com.lyldz.yekun.domain.CurrencyConverter
import com.lyldz.yekun.domain.SupportedCurrencies
import com.lyldz.yekun.ui.CurrencyConverterUiState
import com.lyldz.yekun.ui.YekunUiEvent
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunTheme
import java.math.BigDecimal

private enum class CurrencySide { FROM, TO }

/**
 * P-10: VM hata metni beklenmedik bir teknik/İngilizce istisna taşırsa
 * kullanıcıya sade Türkçe mesaj gösterilir.
 */
private val TechnicalErrorPattern = Regex(
    "(?i)(exception|unable to resolve|failed to|timeout|timed out|socket|ssl|" +
        "unknownhost|connectexception|serialization|eof|broken pipe|unexpected end|http\\s*\\d{3})"
)

private fun friendlyRateError(message: String?): String {
    val raw = message?.trim().orEmpty()
    return if (raw.isEmpty() || TechnicalErrorPattern.containsMatchIn(raw)) {
        "Kurlar yüklenemedi. İnternet bağlantınızı kontrol edip tekrar deneyin."
    } else {
        raw
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyConverterSheet(
    state: CurrencyConverterUiState,
    appCurrencyCode: String,
    onEvent: (YekunUiEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickerSide by remember { mutableStateOf<CurrencySide?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ConverterHeader(onDismiss = onDismiss)
            AmountField(
                amountInput = state.amountInput,
                onAmountChange = { onEvent(YekunUiEvent.SetConverterAmount(it)) }
            )
            CurrencySelectors(
                state = state,
                onPick = { pickerSide = it },
                onSwap = { onEvent(YekunUiEvent.SwapConverterCurrencies) }
            )
            ResultCard(
                state = state,
                onRefresh = { onEvent(YekunUiEvent.RefreshExchangeRates) }
            )
            TransferSection(
                state = state,
                appCurrencyCode = appCurrencyCode,
                onTransfer = { onEvent(YekunUiEvent.TransferConvertedAmount) }
            )
        }
    }

    pickerSide?.let { side ->
        CurrencyPickerDialog(
            title = if (side == CurrencySide.FROM) "Kaynak para birimi" else "Hedef para birimi",
            selectedCode = if (side == CurrencySide.FROM) state.fromCode else state.toCode,
            rates = state.rates,
            emptyMessage = when {
                state.errorMessage != null -> "Kurlar yüklenemedi. Para birimi seçmek için " +
                    "önce kurları yenileyin."
                state.isRefreshing -> "Kurlar yükleniyor…"
                else -> "Kurlar hazırlanıyor…"
            },
            onSelect = { code ->
                onEvent(
                    if (side == CurrencySide.FROM) {
                        YekunUiEvent.SetConverterFrom(code)
                    } else {
                        YekunUiEvent.SetConverterTo(code)
                    }
                )
                pickerSide = null
            },
            onDismiss = { pickerSide = null }
        )
    }
}

@Composable
private fun ConverterHeader(onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Döviz Çevirici",
            style = MaterialTheme.typography.headlineSmall,
            color = YekunTheme.colors.keyContent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        CircleIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Döviz Çevirici'yi kapat",
            onClick = onDismiss
        )
    }
}

@Composable
private fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    // U-08: 40 dp görsel daire korunur, tıklama hedefi 48 dp.
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.chipUnselectedBg)
                .then(
                    if (colors.isOled) {
                        Modifier.border(1.dp, colors.subtleBorder, CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.keyContent,
                modifier = iconModifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AmountField(
    amountInput: String,
    onAmountChange: (String) -> Unit
) {
    // İmleç sıçramasın diye metin alanı kendi durumunu tutar; alan yalnızca sayfa açıkken yaşar.
    var value by remember {
        mutableStateOf(TextFieldValue(amountInput, TextRange(amountInput.length)))
    }
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            if (CurrencyConverter.isValidAmountInput(next.text)) {
                value = next
                onAmountChange(next.text)
            }
        },
        label = { Text("Tutar") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CurrencySelectors(
    state: CurrencyConverterUiState,
    onPick: (CurrencySide) -> Unit,
    onSwap: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CurrencySelectorRow(
            caption = "Kaynak",
            currency = SupportedCurrencies.byCode(state.fromCode),
            onClick = { onPick(CurrencySide.FROM) }
        )
        CircleIconButton(
            icon = YekunIcons.Exchange,
            contentDescription = "Para birimlerini takas et",
            onClick = onSwap,
            iconModifier = Modifier.rotate(90f)
        )
        CurrencySelectorRow(
            caption = "Hedef",
            currency = SupportedCurrencies.byCode(state.toCode),
            onClick = { onPick(CurrencySide.TO) }
        )
    }
}

@Composable
private fun CurrencySelectorRow(
    caption: String,
    currency: Currency,
    onClick: () -> Unit
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .clickable(role = Role.Button, onClickLabel = "Para birimi seç", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedText
            )
            Text(
                text = "${currency.code} · ${currency.name}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.keyContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = currency.symbol,
            style = MaterialTheme.typography.titleLarge,
            color = colors.keyContent
        )
        Icon(
            imageVector = Icons.Rounded.ArrowDropDown,
            contentDescription = null,
            tint = colors.mutedText
        )
    }
}

@Composable
private fun ResultCard(
    state: CurrencyConverterUiState,
    onRefresh: () -> Unit
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(24.dp)
    val amount = CurrencyConverter.parseAmount(state.amountInput)
    val result = amount?.let {
        CurrencyConverter.convert(it, state.fromCode, state.toCode, state.rates)
    }
    val hasRates = state.rates.isNotEmpty()
    val rateError = state.errorMessage

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sonuç",
                style = MaterialTheme.typography.labelLarge,
                color = colors.mutedText,
                modifier = Modifier.weight(1f)
            )
            if (state.isRefreshing) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                }
            } else {
                CircleIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Kurları yenile",
                    onClick = onRefresh
                )
            }
        }

        if (!hasRates) {
            if (rateError != null) {
                Text(
                    text = friendlyRateError(rateError),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = onRefresh) {
                    Text("Tekrar dene", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Text(
                    text = "Kurlar yükleniyor…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText
                )
            }
            return@Column
        }

        Text(
            text = result?.let {
                "${CurrencyConverter.formatAmount(it)} ${CurrencyConverter.label(state.toCode)}"
            } ?: "—",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.keyContent,
            fontWeight = FontWeight.Bold
        )

        val forward = CurrencyConverter.convert(
            BigDecimal.ONE, state.fromCode, state.toCode, state.rates
        )
        val backward = CurrencyConverter.convert(
            BigDecimal.ONE, state.toCode, state.fromCode, state.rates
        )
        if (forward != null && backward != null) {
            RateLine(from = state.fromCode, to = state.toCode, rate = forward)
            RateLine(from = state.toCode, to = state.fromCode, rate = backward)
        } else {
            Text(
                text = "Seçilen para birimi için kur yok.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.expenseColor
            )
        }

        if (rateError != null) {
            // P-06: VM bağlantı (IOException) hatasını "Çevrimdışı…" olarak
            // ayırır; HTTP/parse hatasında genel mesaj gösterilir.
            Text(
                text = if (rateError.startsWith("Çevrimdışı")) {
                    rateError
                } else {
                    "Kurlar güncellenemedi; son bilinen kurlar gösteriliyor."
                },
                style = MaterialTheme.typography.labelLarge,
                color = colors.warningText
            )
        }
        Text(
            text = "Kurlar: ExchangeRate-API · " +
                CurrencyConverter.formatUpdatedAt(state.fetchedAtMillis),
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedText
        )
    }
}

@Composable
private fun RateLine(from: String, to: String, rate: BigDecimal) {
    Text(
        text = "1 ${CurrencyConverter.label(from)} = " +
            "${CurrencyConverter.formatRate(rate)} ${CurrencyConverter.label(to)}",
        style = MaterialTheme.typography.bodyMedium,
        color = YekunTheme.colors.mutedText
    )
}

@Composable
private fun TransferSection(
    state: CurrencyConverterUiState,
    appCurrencyCode: String,
    onTransfer: () -> Unit
) {
    val hasResult = CurrencyConverter.parseAmount(state.amountInput)?.let {
        CurrencyConverter.convert(it, state.fromCode, state.toCode, state.rates)
    } != null && state.rates.isNotEmpty()
    val appSymbol = SupportedCurrencies.byCode(appCurrencyCode).symbol
    val targetIsAppCurrency = state.toCode == appCurrencyCode
    val canTransfer = hasResult && targetIsAppCurrency

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!targetIsAppCurrency) {
            Text(
                text = "Tutara aktarmak için hedef birimi $appSymbol seçin.",
                style = MaterialTheme.typography.bodyMedium,
                color = YekunTheme.colors.mutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        state.transferError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = YekunTheme.colors.expenseColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Button(
            onClick = onTransfer,
            enabled = canTransfer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sonucu tutara aktar")
        }
    }
}

@Composable
private fun CurrencyPickerDialog(
    title: String,
    selectedCode: String,
    rates: Map<String, BigDecimal>,
    emptyMessage: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = YekunTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // U-29/U-19: Kurlar yokken yanıltıcı seçilebilir liste gösterilmez; liste
            // yüklendiğinde 320 dp'lik kaydırılabilir alanda sunulur.
            if (rates.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .selectableGroup()
                ) {
                    items(items = SupportedCurrencies.all, key = { it.code }) { currency ->
                        val available = currency.code in rates
                        val selected = currency.code == selectedCode
                        val color = when {
                            !available -> colors.mutedText
                            selected -> MaterialTheme.colorScheme.primary
                            else -> colors.keyContent
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = selected,
                                    enabled = available,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(currency.code) }
                                )
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = currency.code,
                                style = MaterialTheme.typography.titleSmall,
                                color = color,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.width(44.dp)
                            )
                            Text(
                                text = if (available) currency.name else "${currency.name} (kur yok)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = color,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = currency.symbol,
                                style = MaterialTheme.typography.bodyMedium,
                                color = color
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}
