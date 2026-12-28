package com.lyldz.yekun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.ui.theme.YekunTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun UpdatesSettingsSection(
    update: UpdateUiState,
    onCheckUpdates: () -> Unit,
    onSetAutoCheck: (Boolean) -> Unit,
    onDownloadAndInstall: () -> Unit,
    onInstallReady: () -> Unit,
    onShowNotes: () -> Unit,
    onCancelDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val busy = update.isChecking || update.isDownloading

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Güncellemeler",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            color = colors.keyContent,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.elevatedCard)
                .border(1.dp, colors.subtleBorder, shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Mevcut sürüm",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
                Text(
                    text = formatCurrentVersion(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.keyContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            updateStatusLine(update)

            if (update.phase == UpdatePhase.AVAILABLE) {
                formatLatestVersion(update.latestVersionName)?.let { latest ->
                    Text(
                        text = "Yeni sürüm: $latest" +
                            if (update.apkSizeBytes > 0L) {
                                " · ${formatUpdateSize(update.apkSizeBytes)}"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (update.phase == UpdatePhase.DOWNLOADING || update.phase == UpdatePhase.VERIFYING) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (update.phase == UpdatePhase.DOWNLOADING) {
                            "İndiriliyor... %${updateProgressPercent(update.progress)}"
                        } else {
                            "SHA-256 doğrulanıyor..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            }

            if (update.phase == UpdatePhase.READY_TO_INSTALL) {
                Text(
                    text = "İndirme doğrulandı. Kurulum için sistem ekranı açılacak; " +
                        "imza uyuşmazlığı gibi bir nedenle başarısız olursa eski " +
                        "sürümü kaldırıp tekrar deneyin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }

            val hasDownloadAction = update.isDownloading ||
                update.phase == UpdatePhase.AVAILABLE ||
                (update.phase == UpdatePhase.ERROR && update.latestVersionName != null)
            val checkLabel = when {
                update.isChecking -> "Denetleniyor..."
                hasDownloadAction -> "Denetle"
                else -> "Güncellemeleri Denetle"
            }

            // U-21: indirilebilir sürüm varken "İndir ve Kur" birincil (dolgulu),
            // "Denetle" ikincil (çerçeveli) olur; aksi halde denetleme birincildir.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasDownloadAction) {
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = checkLabel,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (update.isDownloading) {
                        OutlinedButton(
                            onClick = onCancelDownload,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "İptal",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    } else {
                        Button(
                            onClick = onDownloadAndInstall,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (update.phase == UpdatePhase.ERROR) {
                                    "Yeniden Dene"
                                } else {
                                    "İndir ve Kur"
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onCheckUpdates,
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = checkLabel,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (update.phase == UpdatePhase.READY_TO_INSTALL) {
                Button(
                    onClick = onInstallReady,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Kurulumu Başlat", fontWeight = FontWeight.SemiBold)
                }
            }

            if (update.phase == UpdatePhase.AVAILABLE || update.phase == UpdatePhase.READY_TO_INSTALL) {
                OutlinedButton(
                    onClick = onShowNotes,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sürüm Notları", fontWeight = FontWeight.SemiBold)
                }
            }

            if (update.lastCheckedAtMillis > 0L) {
                Text(
                    text = "Son kontrol: ${formatUpdateTimestamp(update.lastCheckedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // U-09: satırın tamamı tek odak (toggleable); içteki Switch ikinci odak üretmez.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .toggleable(
                        value = update.autoCheckEnabled,
                        role = Role.Switch,
                        onValueChange = onSetAutoCheck
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Otomatik güncelleme denetimi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.keyContent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Açılışta GitHub Releases'ten sessizce sürüm kontrolü yapar",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = update.autoCheckEnabled,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.chipSelectedFg,
                        checkedTrackColor = colors.chipSelectedBg,
                        checkedBorderColor = colors.chipSelectedBg
                    )
                )
            }
        }
    }
}

@Composable
private fun updateStatusLine(update: UpdateUiState) {
    val colors = YekunTheme.colors
    val pair: Pair<String, androidx.compose.ui.graphics.Color> = when (update.phase) {
        UpdatePhase.CHECKING -> "Denetleniyor..." to colors.mutedText
        UpdatePhase.AVAILABLE -> "Yeni sürüm mevcut" to MaterialTheme.colorScheme.primary
        UpdatePhase.DOWNLOADING -> "Yeni sürüm indiriliyor..." to colors.mutedText
        UpdatePhase.VERIFYING -> "İndirme doğrulanıyor..." to colors.mutedText
        UpdatePhase.READY_TO_INSTALL -> "Kuruluma hazır" to colors.incomeColor
        UpdatePhase.ERROR -> Pair(
            friendlyUpdateError(update.errorMessage),
            MaterialTheme.colorScheme.error
        )
        UpdatePhase.IDLE -> if (update.latestVersionName == null && update.lastCheckedAtMillis > 0L) {
            "Uygulama güncel" to colors.incomeColor
        } else {
            "Henüz denetlenmedi" to colors.mutedText
        }
    }
    val (text, color) = pair
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (update.phase == UpdatePhase.CHECKING) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = colors.mutedText
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatUpdateTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(
            DateTimeFormatter.ofPattern(
                "d MMMM yyyy, HH:mm",
                Locale.forLanguageTag("tr-TR")
            )
        )

private fun formatUpdateSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    val locale = Locale.forLanguageTag("tr-TR")
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(locale, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(locale, "%.1f MB", mb)
}
