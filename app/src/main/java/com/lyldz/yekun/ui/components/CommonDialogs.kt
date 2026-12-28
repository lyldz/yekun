package com.lyldz.yekun.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.domain.DefaultTags
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.domain.Transaction
import com.lyldz.yekun.domain.TransactionType
import com.lyldz.yekun.domain.TurkishCurrencyFormatter
import com.lyldz.yekun.domain.toTagKind
import com.lyldz.yekun.ui.theme.YekunTheme

/** U-10: renk paletindeki swatch'lar için okunabilir adlar (renk tek kodlama olmasın). */
private val TagColorNames = listOf(
    "Yeşil", "Mavi", "Turuncu", "Sarı", "Mor",
    "Gül", "Pembe", "Turkuaz", "İndigo", "Lime"
)

private fun tagColorLabel(index: Int): String =
    TagColorNames.getOrElse(index) { "Renk ${index + 1}" }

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
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 0.dp)
                ) {
                    itemsIndexed(
                        items = DefaultTags.customColorPalette,
                        key = { _, colorHex -> colorHex }
                    ) { index, colorHex ->
                        val isSelected = selectedColor == colorHex
                        val colorLabel = tagColorLabel(index)
                        // U-08/U-10: 48 dp hedef, 32 dp görsel; seçili durum halka + onay ikonu + semantik.
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .selectable(
                                    selected = isSelected,
                                    role = Role.RadioButton,
                                    onClick = { selectedColor = colorHex }
                                )
                                .semantics { contentDescription = "Renk: $colorLabel" },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorHex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                3.dp,
                                                MaterialTheme.colorScheme.onSurface,
                                                CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF101418),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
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
    var confirmDelete by remember(tag.id) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    // U-24: Etiket silme geri alınamaz; tek dokunuşta silmek yerine açık onay istenir.
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Etiketi sil?") },
            text = {
                Text(
                    "\"${tag.name}\" etiketi silinecek. Bu etikete ait geçmiş kayıtlar " +
                        "korunur; kayıtlarda etiket adı görünmeye devam eder. Bu işlem " +
                        "geri alınamaz."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Etiketi Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Vazgeç")
                }
            }
        )
        return
    }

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
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = { confirmDelete = true },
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
    val parsedAmount = remember(raw) { TurkishCurrencyFormatter.parseDialogAmount(raw) }
    val amountInvalid = raw.isNotBlank() && parsedAmount == null
    val focusManager = LocalFocusManager.current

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
                        raw = TurkishCurrencyFormatter.filterAmountInput(input)
                    },
                    label = { Text("Tutar ($currencySymbol)") },
                    placeholder = { Text("Örn. 45000") },
                    singleLine = true,
                    isError = amountInvalid,
                    supportingText = if (amountInvalid) {
                        { Text("En fazla 10 tam hane ve 2 ondalık girin") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(raw) },
                enabled = parsedAmount != null && parsedAmount > 0L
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
                    .heightIn(max = 360.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(YekunTheme.colors.topCardSurface)
                    .verticalScroll(rememberScrollState())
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
    onSave: (type: TransactionType, rawAmount: String, tagId: Long?, note: String) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember(transaction.id) { mutableStateOf(transaction.type) }
    var rawAmount by remember(transaction.id) {
        mutableStateOf(TurkishCurrencyFormatter.kurusToRawInput(transaction.amountKurus))
    }
    var selectedTagId by remember(transaction.id) { mutableStateOf(transaction.tagId) }
    var note by remember(transaction.id) { mutableStateOf(transaction.note) }
    val parsedAmount = remember(rawAmount) { TurkishCurrencyFormatter.parseDialogAmount(rawAmount) }
    val amountInvalid = rawAmount.isNotBlank() && parsedAmount == null
    val colors = YekunTheme.colors
    val focusManager = LocalFocusManager.current
    // P-02: düzenleme sheet'i yalnız seçili türün etiketlerini gösterir.
    val visibleTags = remember(tags, type) { tags.filter { it.kind == type.toTagKind() } }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = colors.chipSelectedBg,
        selectedLabelColor = colors.chipSelectedFg,
        selectedLeadingIconColor = colors.chipSelectedFg
    )

    // U-14: CurrencyConverterSheet'teki çalışan desen birebir uygulanır; klavye açıkken
    // not alanı ve Kaydet/Sil butonlarına kaydırılarak ulaşılır. ModalBottomSheet'in
    // varsayılan contentWindowInsets'ı alt sistem çubuğu insetini içerdiğinden burada
    // ayrıca WindowInsets sıfırlanmaz; navigationBarsPadding + imePadding çift inset
    // riski mevcut converter deseniyle aynı kabul edilir.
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "İşlemi Düzenle",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // U-18: seçili tür/etiket çipi chipSelectedBg/Fg + onay ikonu ile belirgin.
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = type == TransactionType.EXPENSE,
                    onClick = {
                        type = TransactionType.EXPENSE
                        selectedTagId = selectedTagId?.takeIf { id ->
                            tags.any { it.id == id && it.kind == TransactionType.EXPENSE.toTagKind() }
                        }
                    },
                    label = { Text("Gider (−)") },
                    colors = chipColors,
                    leadingIcon = if (type == TransactionType.EXPENSE) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = type == TransactionType.INCOME,
                    onClick = {
                        type = TransactionType.INCOME
                        selectedTagId = selectedTagId?.takeIf { id ->
                            tags.any { it.id == id && it.kind == TransactionType.INCOME.toTagKind() }
                        }
                    },
                    label = { Text("Gelir (+)") },
                    colors = chipColors,
                    leadingIcon = if (type == TransactionType.INCOME) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }

            OutlinedTextField(
                value = rawAmount,
                onValueChange = { input ->
                    rawAmount = TurkishCurrencyFormatter.filterAmountInput(input)
                },
                label = { Text("Tutar ($currencySymbol)") },
                singleLine = true,
                isError = amountInvalid,
                supportingText = if (amountInvalid) {
                    { Text("En fazla 10 tam hane ve 2 ondalık girin") }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Etiket",
                style = MaterialTheme.typography.labelMedium,
                color = YekunTheme.colors.mutedText
            )

            LazyRow(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = visibleTags, key = { it.id }) { tag ->
                    val selected = selectedTagId == tag.id
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTagId = tag.id },
                        label = { Text(tag.name) },
                        colors = chipColors,
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Not (isteğe bağlı)") },
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )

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
                    onClick = { onSave(type, rawAmount, selectedTagId, note) },
                    enabled = parsedAmount != null && parsedAmount > 0L,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text("Kaydet", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
