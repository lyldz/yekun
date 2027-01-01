package com.lyldz.yekun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    modifier: Modifier = Modifier,
    showHeader: Boolean = true
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val busy = update.isChecking || update.isDownloading
    val hasDownloadAction = !update.isDownloading && (
        update.phase == UpdatePhase.AVAILABLE ||
            (update.phase == UpdatePhase.ERROR && update.latestVersionName != null)
        )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showHeader) {
            Text(
                text = "Güncellemeler",
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                color = colors.keyContent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.elevatedCard)
                .border(1.dp, colors.subtleBorder, shape)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Mevcut sürüm",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = formatCurrentVersion(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.keyContent,
                            maxLines = 1
                        )
                    }
                    UpdateStatusPill(update = update)
                }

                if (update.phase == UpdatePhase.ERROR && !update.errorMessage.isNullOrBlank()) {
                    Text(
                        text = update.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (update.phase == UpdatePhase.AVAILABLE) {
                    formatLatestVersion(update.latestVersionName)?.let { latest ->
                        Text(
                            text = "Yeni sürüm: $latest" +
                                if (update.apkSizeBytes > 0L) {
                                    " · ${formatUpdateSize(update.apkSizeBytes)}"
                                } else {
                                    ""
                                },
                            style = MaterialTheme.typography.bodyMedium,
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

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (update.phase == UpdatePhase.READY_TO_INSTALL) {
                        Button(
                            onClick = onInstallReady,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kurulumu Başlat", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (hasDownloadAction) {
                        Button(
                            onClick = onDownloadAndInstall,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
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

                    if (update.isDownloading) {
                        OutlinedButton(
                            onClick = onCancelDownload,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "İptal",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    } else if (hasDownloadAction || update.phase == UpdatePhase.READY_TO_INSTALL) {
                        OutlinedButton(
                            onClick = onCheckUpdates,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (update.isChecking) {
                                    "Denetleniyor..."
                                } else {
                                    "Güncellemeleri Denetle"
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Button(
                            onClick = onCheckUpdates,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (update.isChecking) {
                                    "Denetleniyor..."
                                } else {
                                    "Güncellemeleri Denetle"
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (update.phase == UpdatePhase.AVAILABLE ||
                        update.phase == UpdatePhase.READY_TO_INSTALL
                    ) {
                        OutlinedButton(
                            onClick = onShowNotes,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Sürüm Notları", fontWeight = FontWeight.SemiBold)
                        }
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
            }

            HorizontalDivider(thickness = 1.dp, color = colors.subtleBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = update.autoCheckEnabled,
                        role = Role.Switch,
                        onValueChange = onSetAutoCheck
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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
private fun UpdateStatusPill(update: UpdateUiState) {
    val colors = YekunTheme.colors
    val status: Triple<String, Color, Color> = when (update.phase) {
        UpdatePhase.CHECKING -> Triple(
            "Denetleniyor",
            colors.chipUnselectedBg,
            colors.mutedText
        )
        UpdatePhase.AVAILABLE -> Triple(
            "Yeni sürüm",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        UpdatePhase.DOWNLOADING -> Triple(
            "İndiriliyor",
            colors.chipUnselectedBg,
            MaterialTheme.colorScheme.primary
        )
        UpdatePhase.VERIFYING -> Triple(
            "Doğrulanıyor",
            colors.chipUnselectedBg,
            MaterialTheme.colorScheme.primary
        )
        UpdatePhase.READY_TO_INSTALL -> Triple(
            "Kuruluma hazır",
            colors.chipSelectedBg,
            colors.chipSelectedFg
        )
        UpdatePhase.ERROR -> Triple(
            "Hata",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        UpdatePhase.IDLE -> if (update.latestVersionName == null && update.lastCheckedAtMillis > 0L) {
            Triple(
                "Güncel",
                colors.incomeColor.copy(alpha = 0.14f),
                colors.incomeColor
            )
        } else {
            Triple(
                "Denetlenmedi",
                colors.chipUnselectedBg,
                colors.mutedText
            )
        }
    }
    val (label, bg, fg) = status
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (update.phase == UpdatePhase.CHECKING) {
            CircularProgressIndicator(
                modifier = Modifier.size(12.dp),
                strokeWidth = 1.8.dp,
                color = fg
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fg)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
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
