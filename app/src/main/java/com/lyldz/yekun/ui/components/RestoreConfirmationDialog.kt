package com.lyldz.yekun.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.data.backup.BackupPreview
import com.lyldz.yekun.data.backup.BackupRestoreMode
import com.lyldz.yekun.ui.theme.YekunTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BackupDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.forLanguageTag("tr-TR"))

@Composable
fun RestoreConfirmationDialog(
    preview: BackupPreview,
    source: String?,
    onConfirm: (BackupRestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = YekunTheme.colors
    var step by remember(preview) { mutableIntStateOf(1) }
    var selectedMode by remember(preview) {
        mutableStateOf(BackupRestoreMode.MERGE_MISSING)
    }

    val sourceBadge = if (source?.equals("Google Drive", ignoreCase = true) == true) {
        "Google Drive"
    } else {
        "JSON Dosyası"
    }
    val exportedAtText = remember(preview.exportedAtEpochMillis) {
        Instant.ofEpochMilli(preview.exportedAtEpochMillis)
            .atZone(ZoneId.systemDefault())
            .format(BackupDateFormatter)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Yedeği Geri Yükle",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.keyContent,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.chipUnselectedBg)
                        .border(1.dp, colors.subtleBorder, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = sourceBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.chipUnselectedFg,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.topCardSurface)
                        .border(1.dp, colors.subtleBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Yedek Tarihi",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                    Text(
                        text = exportedAtText,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.keyContent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${preview.transactionCount} işlem · " +
                            "${preview.tagCount} etiket · ${preview.monthCount} ay",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }

                if (step == 1) {
                    Column(
                        modifier = Modifier.selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RestoreModeOption(
                            title = "Mevcut verilerle birleştir",
                            description = "Sadece eksik kayıtlar eklenir, mevcut kayıtlar korunur.",
                            selected = selectedMode == BackupRestoreMode.MERGE_MISSING,
                            onSelect = { selectedMode = BackupRestoreMode.MERGE_MISSING }
                        )
                        RestoreModeOption(
                            title = "Mevcut verilerin üzerine yaz",
                            description = "Mevcut tüm kayıtlar silinip yedektekiler yüklenir.",
                            selected = selectedMode == BackupRestoreMode.REPLACE_ALL,
                            onSelect = { selectedMode = BackupRestoreMode.REPLACE_ALL }
                        )
                    }
                } else {
                    val isReplace = selectedMode == BackupRestoreMode.REPLACE_ALL
                    Text(
                        text = if (isReplace) {
                            // P-08: REPLACE_ALL yedekteki para birimi/tema/parıltı ayarını da uygular.
                            "Mevcut tüm işlemler ve özel etiketler silinip " +
                                "yedekteki kayıtlar yüklenecek. Yedekteki para birimi, tema ve " +
                                "parıltı ayarı da uygulanacak. Bu işlem geri alınamaz."
                        } else {
                            "Mevcut kayıtlarınız korunacak; yalnızca sizde " +
                                "bulunmayan eksik kayıtlar eklenecek."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isReplace) {
                            MaterialTheme.colorScheme.error
                        } else {
                            colors.mutedText
                        },
                        fontWeight = if (isReplace) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(onClick = { step = 2 }) {
                    Text("Devam Et")
                }
            } else {
                val isReplace = selectedMode == BackupRestoreMode.REPLACE_ALL
                Button(
                    onClick = { onConfirm(selectedMode) },
                    colors = if (isReplace) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(if (isReplace) "Evet, Üzerine Yaz" else "Evet, Birleştir")
                }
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
private fun RestoreModeOption(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else colors.subtleBorder,
                shape = shape
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = null
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.keyContent
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )
        }
    }
}
