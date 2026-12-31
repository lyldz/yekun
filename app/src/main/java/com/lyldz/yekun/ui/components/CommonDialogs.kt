package com.lyldz.yekun.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.domain.DefaultTags
import com.lyldz.yekun.domain.PeriodHelper
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunTheme
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

private const val MAX_NOTE_LENGTH = 200

@Composable
fun AddTagDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(DefaultTags.customColorPalette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Etiket") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    label = { Text("Etiket adı") },
                    placeholder = { Text("Örn. Kahve, Abonelik") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Renk",
                    style = MaterialTheme.typography.labelMedium,
                    color = YekunTheme.colors.mutedText
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(DefaultTags.customColorPalette) { colorHex ->
                        val isSelected = selectedColor == colorHex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(colorHex))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedColor = colorHex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, selectedColor) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

@Composable
fun RenameTagDialog(
    tag: Tag,
    onDismiss: () -> Unit,
    onRename: (newName: String) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember(tag.id) { mutableStateOf(tag.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Etiketi Düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    label = { Text("Etiket adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Etiketi Sil (geçmiş kayıtlar korunur)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onRename(name) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

@Composable
fun QuickSalaryDialog(
    currencySymbol: String,
    monthLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (rawAmount: String) -> Unit
) {
    var raw by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Maaşını Gir") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$monthLabel için başlangıç gelirini ekle. Sonradan ek gelir veya harcama girmeye devam edebilirsin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = YekunTheme.colors.mutedText
                )
                OutlinedTextField(
                    value = raw,
                    onValueChange = { input ->
                        raw = TurkishCurrencyFormatter.limitAmountInput(input)
                    },
                    label = { Text("Tutar ($currencySymbol)") },
                    placeholder = { Text("Örn. 45000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(raw) },
                enabled = TurkishCurrencyFormatter.parseToKurus(raw) > 0L
            ) {
                Text("Kasaya Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        }
    )
}

@Composable
fun PeriodSummaryDialog(
    summaryText: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dönem Özeti") },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(YekunTheme.colors.topCardSurface)
                    .padding(14.dp)
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = YekunTheme.colors.keyContent
                )
            }
        },
        confirmButton = {
            Button(onClick = onShare) {
                Text("Paylaş")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionBottomSheet(
    transaction: Transaction,
    tags: List<Tag>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        rawAmount: String,
        tagId: Long?,
        note: String,
        timestampMillis: Long
    ) -> Unit,
    onDelete: () -> Unit,
    zoneId: ZoneId = ZoneId.systemDefault()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember(transaction.id) { mutableStateOf(transaction.type) }
    var rawAmount by remember(transaction.id) {
        mutableStateOf(TurkishCurrencyFormatter.kurusToRawInput(transaction.amountKurus))
    }
    var selectedTagId by remember(transaction.id) { mutableStateOf(transaction.tagId) }
    var note by remember(transaction.id) { mutableStateOf(transaction.note) }
    var selectedTimestampMillis by remember(transaction.id) {
        mutableLongStateOf(transaction.timestampMillis)
    }
    var showDatePicker by remember(transaction.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "İşlemi Düzenle",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = type == TransactionType.EXPENSE,
                    onClick = { type = TransactionType.EXPENSE },
                    label = { Text("Gider (−)") }
                )
                FilterChip(
                    selected = type == TransactionType.INCOME,
                    onClick = { type = TransactionType.INCOME },
                    label = { Text("Gelir (+)") }
                )
            }

            OutlinedTextField(
                value = rawAmount,
                onValueChange = { input ->
                    rawAmount = TurkishCurrencyFormatter.limitAmountInput(input)
                },
                label = { Text("Tutar ($currencySymbol)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Etiket",
                style = MaterialTheme.typography.labelMedium,
                color = YekunTheme.colors.mutedText
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items = tags, key = { it.id }) { tag ->
                    FilterChip(
                        selected = selectedTagId == tag.id,
                        onClick = { selectedTagId = tag.id },
                        label = { Text(tag.name) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(MAX_NOTE_LENGTH) },
                label = { Text("Not (isteğe bağlı)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, YekunTheme.colors.subtleBorder, RoundedCornerShape(12.dp))
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = YekunIcons.Calendar,
                    contentDescription = null,
                    tint = YekunTheme.colors.mutedText,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tarih ve saat",
                        style = MaterialTheme.typography.labelSmall,
                        color = YekunTheme.colors.mutedText
                    )
                    Text(
                        text = PeriodHelper.formatTimestampShort(selectedTimestampMillis, zoneId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Değiştir",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Sil")
                }

                Button(
                    onClick = { onSave(type, rawAmount, selectedTagId, note, selectedTimestampMillis) },
                    enabled = TurkishCurrencyFormatter.parseToKurus(rawAmount) > 0L,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text("Kaydet", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val currentLocalDate = Instant.ofEpochMilli(selectedTimestampMillis)
            .atZone(zoneId)
            .toLocalDate()
        val initialUtcMillis = currentLocalDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { pickedUtcMillis ->
                            val pickedDate = Instant.ofEpochMilli(pickedUtcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            val originalTime = Instant.ofEpochMilli(selectedTimestampMillis)
                                .atZone(zoneId)
                                .toLocalTime()
                            selectedTimestampMillis = pickedDate
                                .atTime(originalTime)
                                .atZone(zoneId)
                                .toInstant()
                                .toEpochMilli()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Seç")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Vazgeç")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
