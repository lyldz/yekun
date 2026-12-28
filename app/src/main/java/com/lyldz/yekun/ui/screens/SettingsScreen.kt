package com.lyldz.yekun.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.BuildConfig
import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.ui.YekunUiEvent
import com.lyldz.yekun.ui.YekunUiState
import com.lyldz.yekun.ui.UpdatesSettingsSection
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    onBack: () -> Unit,
    onPickJsonImport: () -> Unit = {},
    onConnectDrive: () -> Unit = {},
    onBackupToDrive: () -> Unit = {},
    onRestoreFromDrive: () -> Unit = {},
    onDisconnectDrive: () -> Unit = {},
    onSaveSafBackup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    var resetStep by remember { mutableStateOf(0) }
    var confirmDisconnectDrive by remember { mutableStateOf(false) }
    var confirmDriveOverwrite by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBackground)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "settings_top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsCircleButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Ayarlardan geri dön",
                        onClick = onBack
                    )
                    Text(
                        text = "Ayarlar",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.keyContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item(key = "settings_appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Görünüm")
                    ThemeSelector(
                        selectedMode = state.settings.themeMode,
                        onSelect = { mode -> onEvent(YekunUiEvent.SetThemeMode(mode)) }
                    )
                    SettingsSwitchCard(
                        title = "Parıltı Efekti",
                        description = "Yalnızca OLED Koyu temada bakiye " +
                            "etrafında ışıltılı vurgu (varsayılan: kapalı)",
                        checked = state.settings.glowEnabled,
                        enabled = state.settings.themeMode == AppThemeMode.OLED_DARK,
                        onCheckedChange = { enabled ->
                            onEvent(YekunUiEvent.SetGlowEnabled(enabled))
                        }
                    )
                }
            }

            item(key = "settings_general") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Genel")
                    CurrencySelector(
                        selected = state.settings.currency,
                        onSelect = { currency -> onEvent(YekunUiEvent.SetCurrency(currency)) }
                    )
                    SettingsSwitchCard(
                        title = "Haptik Geri Bildirim",
                        description = "Tuş basışlarında ve işlemlerde hafif titreşim",
                        checked = state.settings.hapticsEnabled,
                        onCheckedChange = { enabled ->
                            onEvent(YekunUiEvent.SetHapticsEnabled(enabled))
                        }
                    )
                }
            }

            // U-22: Veri güvenliği (yedekleme/geri yükleme) etiket yönetiminin üstünde;
            // güncelleme ayarları en alta alınır.
            item(key = "settings_data") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Yedekleme ve Geri Yükleme")
                    DriveBackupCard(
                        state = state,
                        onConnect = onConnectDrive,
                        onBackupNow = {
                            if (state.driveBackupState.driveLastBackupEpochMillis > 0L) {
                                confirmDriveOverwrite = true
                            } else {
                                onBackupToDrive()
                            }
                        },
                        onRestore = onRestoreFromDrive,
                        onDisconnect = { confirmDisconnectDrive = true }
                    )
                    SafBackupCard(
                        onSaveSafBackup = onSaveSafBackup,
                        onPickJsonImport = onPickJsonImport
                    )
                    DataActionCard(
                        icon = YekunIcons.Summary,
                        title = "CSV'ye Aktar (Excel)",
                        description = "Tüm işlemleri tablo olarak paylaş",
                        onClick = { onEvent(YekunUiEvent.RequestExportCsv) }
                    )
                    DataActionCard(
                        icon = Icons.Rounded.Delete,
                        title = "Tüm Verileri Sıfırla",
                        description = "Yalnızca bu cihazdaki işlem ve etiketleri kalıcı olarak sil",
                        onClick = { resetStep = 1 },
                        destructive = true
                    )
                }
            }

            item(key = "settings_tags_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionHeader("Etiket Yönetimi")
                    TextButton(
                        onClick = { onEvent(YekunUiEvent.SetAddTagDialogVisible(true)) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = "Yeni Ekle",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item(key = "settings_tags_list") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.tags.forEach { tag ->
                        TagManagementRow(
                            tag = tag,
                            onClick = { onEvent(YekunUiEvent.SetEditingTag(tag)) }
                        )
                    }
                }
            }

            item(key = "settings_updates") {
                UpdatesSettingsSection(
                    update = state.update,
                    onCheckUpdates = { onEvent(YekunUiEvent.CheckForUpdates) },
                    onSetAutoCheck = { enabled ->
                        onEvent(YekunUiEvent.SetAutoUpdateCheckEnabled(enabled))
                    },
                    onDownloadAndInstall = {
                        onEvent(YekunUiEvent.DownloadAndInstallUpdate)
                    },
                    onInstallReady = {
                        onEvent(YekunUiEvent.InstallDownloadedUpdate)
                    },
                    onShowNotes = {
                        onEvent(YekunUiEvent.SetReleaseNotesDialogVisible(true))
                    },
                    onCancelDownload = {
                        onEvent(YekunUiEvent.CancelUpdateDownload)
                    }
                )
            }

            item(key = "settings_footer") {
                Text(
                    text = "Yekün · v${BuildConfig.VERSION_NAME} · İnternet yalnızca döviz kurları, " +
                        "güncelleme denetimi ve isteğe bağlı Drive yedeği için kullanılır",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        if (resetStep == 1) {
            AlertDialog(
                onDismissRequest = { resetStep = 0 },
                title = { Text("Tüm Verileri Sıfırla") },
                text = {
                    Text(
                        "Yalnızca bu cihazdaki tüm işlemler ve özel etiketler silinip " +
                            "varsayılan etiketler geri yüklenecek. Google Drive yedeğiniz, " +
                            "para birimi/tema/parıltı ayarlarınız korunur. Bu işlemden önce " +
                            "JSON yedeği almanız önerilir."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { resetStep = 2 },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Devam Et")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { resetStep = 0 }) {
                        Text("Vazgeç")
                    }
                }
            )
        }

        if (resetStep == 2) {
            AlertDialog(
                onDismissRequest = { resetStep = 0 },
                title = { Text("Emin misiniz?") },
                text = {
                    Text(
                        "Bu işlem geri alınamaz. Bu cihazdaki tüm kasa kayıtları ve özel " +
                            "etiketler kalıcı olarak silinecek; geçici paylaşım kopyaları ve " +
                            "indirilen güncelleme dosyaları temizlenecek. Drive yedeğiniz ve " +
                            "ayarlarınız korunur."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            resetStep = 0
                            onEvent(YekunUiEvent.ResetAllData)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Evet, Kalıcı Olarak Sil")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { resetStep = 0 }) {
                        Text("Vazgeç")
                    }
                }
            )
        }

        // U-24: Drive yedeğinin üzerine yazma onayı (mevcut yedek varsa).
        if (confirmDriveOverwrite) {
            AlertDialog(
                onDismissRequest = { confirmDriveOverwrite = false },
                title = { Text("Drive yedeğinin üzerine yazılsın mı?") },
                text = {
                    Text(
                        "Drive'daki son yedek (${formatDriveTimestamp(state.driveBackupState.driveLastBackupEpochMillis)}, " +
                            "${formatFileSize(state.driveBackupState.driveLastBackupSizeBytes)}) " +
                            "bu cihazdaki güncel verilerle değiştirilecek. Bu işlem geri alınamaz."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmDriveOverwrite = false
                            onBackupToDrive()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Üzerine Yaz")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDriveOverwrite = false }) {
                        Text("Vazgeç")
                    }
                }
            )
        }

        // U-24: Drive bağlantısını kesme onayı.
        if (confirmDisconnectDrive) {
            AlertDialog(
                onDismissRequest = { confirmDisconnectDrive = false },
                title = { Text("Google Drive bağlantısı kesilsin mi?") },
                text = {
                    Text(
                        "Google hesabınızın erişim izni kaldırılacak ve bu cihazdaki Drive " +
                            "bağlantı bilgileri silinecek. Drive'daki mevcut yedek dosyalarınız " +
                            "silinmez; yeniden bağlandığınızda geri yükleyebilirsiniz."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmDisconnectDrive = false
                            onDisconnectDrive()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Bağlantıyı Kes")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDisconnectDrive = false }) {
                        Text("Vazgeç")
                    }
                }
            )
        }
    }
}

@Composable
private fun DriveBackupCard(
    state: YekunUiState,
    onConnect: () -> Unit,
    onBackupNow: () -> Unit,
    onRestore: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val drive = state.driveBackupState

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Google Drive Yedeği",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.keyContent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Yedekler yalnızca kendi Google Drive hesabınızın " +
                        "gizli uygulama alanında saklanır",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (drive.driveConnected) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.chipSelectedBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Bağlı",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.chipSelectedFg,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (!drive.driveConnected) {
            Button(
                onClick = onConnect,
                enabled = !state.isDriveBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isDriveBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                }
                Text(
                    text = "Google Drive'a Bağlan",
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            if (drive.driveLastBackupEpochMillis > 0L) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Son Yedek",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                    Text(
                        text = formatDriveTimestamp(drive.driveLastBackupEpochMillis),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.keyContent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = formatFileSize(drive.driveLastBackupSizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            } else {
                Text(
                    text = "Henüz yedek alınmadı",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }

            if (state.isDriveBusy) {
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
                        text = state.driveBusyMessage ?: "Google Drive işlemi sürüyor...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            }

            Button(
                onClick = onBackupNow,
                enabled = !state.isDriveBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Şimdi Drive'a Yedekle",
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedButton(
                onClick = onRestore,
                enabled = !state.isDriveBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Drive'dan Geri Yükle",
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedButton(
                onClick = onDisconnect,
                enabled = !state.isDriveBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "Bağlantıyı Kes",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SafBackupCard(
    onSaveSafBackup: () -> Unit,
    onPickJsonImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Dosya Yedeği (Çevrimdışı / SAF)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.keyContent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Yedeği cihazınıza JSON dosyası olarak kaydedin veya " +
                "bir dosyadan geri yükleyin.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Button(
            onClick = onSaveSafBackup,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = YekunIcons.Upload,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "Yedeği Dosyaya Kaydet (JSON)",
                fontWeight = FontWeight.SemiBold
            )
        }
        OutlinedButton(
            onClick = onPickJsonImport,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = YekunIcons.Download,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "Dosyadan Geri Yükle (JSON)",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun formatDriveTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Henüz yedek alınmadı"
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(
            DateTimeFormatter.ofPattern(
                "d MMMM yyyy, HH:mm",
                Locale.forLanguageTag("tr-TR")
            )
        )
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    val locale = Locale.forLanguageTag("tr-TR")
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(locale, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(locale, "%.1f MB", mb)
    return String.format(locale, "%.1f GB", mb / 1024.0)
}

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        modifier = modifier
            .padding(top = 4.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = YekunTheme.colors.keyContent,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SettingsCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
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
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ThemeSelector(
    selectedMode: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppThemeMode.entries.forEach { mode ->
            val selected = selectedMode == mode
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
                    // U-09: seçili tema semantiği (seçili durum + radyo rolü).
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(mode) }
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.keyContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .then(
                            if (selected) {
                                Modifier.background(MaterialTheme.colorScheme.primary)
                            } else {
                                Modifier.border(1.5.dp, colors.subtleBorder, CircleShape)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            // U-09: satırın tamamı tek odak; içteki Switch ikinci odak üretmez.
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.keyContent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.chipSelectedFg,
                checkedTrackColor = colors.chipSelectedBg,
                checkedBorderColor = colors.chipSelectedBg
            )
        )
    }
}

@Composable
private fun CurrencySelector(
    selected: CurrencyOption,
    onSelect: (CurrencyOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Para Birimi",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.keyContent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // U-09: tek seçimli para birimi grubu; seçili durum semantiği.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CurrencyOption.entries.forEach { option ->
                val isSelected = option == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg
                        )
                        .then(
                            if (!isSelected && colors.isOled) {
                                Modifier.border(1.dp, colors.subtleBorder, RoundedCornerShape(50))
                            } else {
                                Modifier
                            }
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(option) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.symbol,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) colors.chipSelectedFg else colors.chipUnselectedFg,
                        maxLines = 1
                    )
                }
            }
        }
        Text(
            text = selected.label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TagManagementRow(
    tag: Tag,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(Color(tag.colorHex))
        )
        Text(
            text = tag.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = colors.keyContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "${tag.name} etiketini düzenle",
            tint = colors.mutedText,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DataActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false
) {
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val errorColor = MaterialTheme.colorScheme.error
    val iconTint = if (destructive) errorColor else MaterialTheme.colorScheme.primary
    val titleColor = if (destructive) errorColor else colors.keyContent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(
                width = 1.dp,
                color = if (destructive) errorColor.copy(alpha = 0.35f) else colors.subtleBorder,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (destructive) {
                        errorColor.copy(alpha = 0.14f)
                    } else {
                        colors.chipUnselectedBg
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
