package com.lyldz.yekun.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.BuildConfig
import com.lyldz.yekun.domain.AppThemeMode
import com.lyldz.yekun.domain.CurrencyOption
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.ui.UpdatePhase
import com.lyldz.yekun.ui.UpdatesSettingsSection
import com.lyldz.yekun.ui.YekunUiEvent
import com.lyldz.yekun.ui.YekunUiState
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SettingsCardShape = RoundedCornerShape(20.dp)

private enum class SettingsTab(
    val label: String,
    val subtitle: String
) {
    GENERAL(
        label = "Genel",
        subtitle = "Tema, para birimi ve cihaz tercihleri"
    ),
    TAGS(
        label = "Etiketler",
        subtitle = "Kategori etiketlerini düzenle veya yenisini ekle"
    ),
    DATA(
        label = "Veri",
        subtitle = "Yedekleme, geri yükleme ve dışa aktarım"
    ),
    APP(
        label = "Uygulama",
        subtitle = "Sürüm bilgisi ve güncelleme denetimi"
    )
}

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
    val scope = rememberCoroutineScope()
    var resetStep by rememberSaveable { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { SettingsTab.entries.size }
    )
    val currentTab = SettingsTab.entries[pagerState.currentPage]
    val hasActionableUpdate = state.update.phase == UpdatePhase.AVAILABLE ||
        state.update.phase == UpdatePhase.READY_TO_INSTALL

    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val compactHeader = maxHeight < 520.dp || fontScale >= 1.5f
        val maxHeaderHeight = if (maxHeight > 240.dp) {
            maxOf(maxHeight * 0.45f, 108.dp)
        } else {
            maxHeight * 0.5f
        }

        Column(modifier = Modifier.fillMaxSize()) {
            SettingsHeader(
                currentTab = currentTab,
                hasActionableUpdate = hasActionableUpdate,
                compact = compactHeader,
                onBack = onBack,
                onSelectTab = { tab ->
                    scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                },
                modifier = Modifier
                    .heightIn(max = maxHeaderHeight)
                    .verticalScroll(rememberScrollState())
            )

            HorizontalDivider(
                thickness = 1.dp,
                color = colors.subtleBorder.copy(alpha = 0.7f)
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                key = { page -> SettingsTab.entries[page].name }
            ) { page ->
                when (SettingsTab.entries[page]) {
                    SettingsTab.GENERAL -> GeneralSettingsTab(
                        state = state,
                        onEvent = onEvent
                    )
                    SettingsTab.TAGS -> TagsSettingsTab(
                        tags = state.tags,
                        onAddTag = { onEvent(YekunUiEvent.SetAddTagDialogVisible(true)) },
                        onEditTag = { tag -> onEvent(YekunUiEvent.SetEditingTag(tag)) }
                    )
                    SettingsTab.DATA -> DataSettingsTab(
                        state = state,
                        onConnectDrive = onConnectDrive,
                        onBackupToDrive = onBackupToDrive,
                        onRestoreFromDrive = onRestoreFromDrive,
                        onDisconnectDrive = onDisconnectDrive,
                        onSaveSafBackup = onSaveSafBackup,
                        onPickJsonImport = onPickJsonImport,
                        onExportCsv = { onEvent(YekunUiEvent.RequestExportCsv) },
                        onRequestReset = { resetStep = 1 }
                    )
                    SettingsTab.APP -> AppSettingsTab(
                        state = state,
                        onEvent = onEvent
                    )
                }
            }
        }
    }

    if (resetStep == 1) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text("Tüm Verileri Sıfırla") },
            text = {
                Text(
                    "Tüm işlemler ve özel etiketler silinecek. Bu işlemden önce " +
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
                    "Bu işlem geri alınamaz. Tüm kasa kayıtları ve özel etiketler " +
                        "kalıcı olarak silinecek."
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
}

@Composable
private fun SettingsHeader(
    currentTab: SettingsTab,
    hasActionableUpdate: Boolean,
    compact: Boolean,
    onBack: () -> Unit,
    onSelectTab: (SettingsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val tabRowState = rememberLazyListState()

    LaunchedEffect(currentTab) {
        tabRowState.animateScrollToItem(currentTab.ordinal)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = if (compact) 6.dp else 8.dp,
                bottom = if (compact) 8.dp else 12.dp
            )
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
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
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.keyContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                SettingsCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Ayarlardan geri dön",
                    onClick = onBack
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Ayarlar",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.keyContent,
                    maxLines = 1
                )
                AnimatedContent(
                    targetState = currentTab.subtitle,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "settings_tab_subtitle"
                ) { subtitle ->
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }

        LazyRow(
            state = tabRowState,
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = SettingsTab.entries,
                key = { _, tab -> tab.name }
            ) { _, tab ->
                val selected = tab == currentTab
                val showDot = tab == SettingsTab.APP && hasActionableUpdate
                val chipDesc = if (showDot) "${tab.label}, güncelleme mevcut" else tab.label
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) colors.chipSelectedBg else colors.chipUnselectedBg
                        )
                        .then(
                            if (!selected && colors.isOled) {
                                Modifier.border(1.dp, colors.subtleBorder, RoundedCornerShape(50))
                            } else {
                                Modifier
                            }
                        )
                        .semantics { contentDescription = chipDesc }
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) }
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.chipSelectedFg else colors.chipUnselectedFg,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    if (showDot) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        colors.chipSelectedFg
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralSettingsTab(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "general_appearance", contentType = "group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(
                    title = "Görünüm",
                    description = "Uygulamanın renk paletini ve OLED parlama efektini seçin"
                )
                SettingsGroupCard {
                    ThemeSelectorRows(
                        selectedMode = state.settings.themeMode,
                        onSelect = { mode -> onEvent(YekunUiEvent.SetThemeMode(mode)) }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.subtleBorder)
                    SettingsSwitchRow(
                        title = "Parıltı Efekti",
                        description = if (colors.isDark) {
                            "OLED koyu temada bakiye etrafında ışıltılı vurgu"
                        } else {
                            "Yalnızca koyu temada etkin"
                        },
                        checked = state.settings.glowEnabled,
                        enabled = colors.isDark,
                        onCheckedChange = { enabled ->
                            onEvent(YekunUiEvent.SetGlowEnabled(enabled))
                        }
                    )
                }
            }
        }

        item(key = "general_preferences", contentType = "group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(
                    title = "Tercihler",
                    description = "Para birimi biçimi ve dokunsal geri bildirim"
                )
                SettingsGroupCard {
                    CurrencySelectorSection(
                        selected = state.settings.currency,
                        onSelect = { currency -> onEvent(YekunUiEvent.SetCurrency(currency)) }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.subtleBorder)
                    SettingsSwitchRow(
                        title = "Haptik Geri Bildirim",
                        description = "Tuş basışlarında ve işlemlerde hafif titreşim",
                        checked = state.settings.hapticsEnabled,
                        onCheckedChange = { enabled ->
                            onEvent(YekunUiEvent.SetHapticsEnabled(enabled))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TagsSettingsTab(
    tags: List<Tag>,
    onAddTag: () -> Unit,
    onEditTag: (Tag) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val customTags = remember(tags) { tags.filter { !it.isDefault } }
    val defaultTags = remember(tags) { tags.filter { it.isDefault } }
    val hasSplit = customTags.isNotEmpty() && defaultTags.isNotEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 32.dp)
    ) {
        item(key = "tags_header", contentType = "header") {
            Column(modifier = Modifier.padding(bottom = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Etiket Yönetimi",
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.keyContent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.chipUnselectedBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${tags.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Text(
                            text = "Düzenlemek için bir etikete dokunun",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText
                        )
                    }

                    Button(
                        onClick = onAddTag,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = "Yeni Ekle",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (tags.isEmpty()) {
            item(key = "tags_empty", contentType = "empty") {
                SettingsGroupCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Henüz etiket yok",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.keyContent
                        )
                        Text(
                            text = "Harcama ve gelirlerinizi gruplamak için yeni bir etiket oluşturun.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                        OutlinedButton(
                            onClick = onAddTag,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Etiket Oluştur", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else if (hasSplit) {
            lazyTagGroup(
                keyPrefix = "custom",
                tags = customTags,
                headerTitle = "Özel Etiketler",
                cardBackground = colors.elevatedCard,
                borderColor = colors.subtleBorder,
                onEditTag = onEditTag
            )
            item(key = "tags_group_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
            lazyTagGroup(
                keyPrefix = "default",
                tags = defaultTags,
                headerTitle = "Varsayılan Etiketler",
                cardBackground = colors.elevatedCard,
                borderColor = colors.subtleBorder,
                onEditTag = onEditTag
            )
        } else {
            lazyTagGroup(
                keyPrefix = "all",
                tags = tags,
                headerTitle = null,
                cardBackground = colors.elevatedCard,
                borderColor = colors.subtleBorder,
                onEditTag = onEditTag
            )
        }
    }
}

@Composable
private fun DataSettingsTab(
    state: YekunUiState,
    onConnectDrive: () -> Unit,
    onBackupToDrive: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onSaveSafBackup: () -> Unit,
    onPickJsonImport: () -> Unit,
    onExportCsv: () -> Unit,
    onRequestReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "data_cloud", contentType = "group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(
                    title = "Bulut Yedeği",
                    description = "Kayıtlarınızı kendi Google Drive hesabınızda güvenle saklayın"
                )
                DriveBackupCard(
                    state = state,
                    onConnect = onConnectDrive,
                    onBackupNow = onBackupToDrive,
                    onRestore = onRestoreFromDrive,
                    onDisconnect = onDisconnectDrive
                )
            }
        }

        item(key = "data_local", contentType = "group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(
                    title = "Yerel Yedek ve Aktarım",
                    description = "Çevrimdışı JSON dosyası veya Excel uyumlu CSV oluşturun"
                )
                SettingsGroupCard {
                    SafBackupSection(
                        onSaveSafBackup = onSaveSafBackup,
                        onPickJsonImport = onPickJsonImport
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.subtleBorder)
                    DataActionRow(
                        icon = YekunIcons.Summary,
                        title = "CSV'ye Aktar (Excel)",
                        description = "Tüm işlemleri tablo olarak paylaş",
                        onClick = onExportCsv
                    )
                }
            }
        }

        item(key = "data_danger", contentType = "danger") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(
                    title = "Tehlikeli Bölge",
                    titleColor = MaterialTheme.colorScheme.error
                )
                DestructiveActionCard(
                    icon = Icons.Rounded.Delete,
                    title = "Tüm Verileri Sıfırla",
                    description = "İşlemleri ve özel etiketleri kalıcı olarak sil",
                    onClick = onRequestReset
                )
            }
        }
    }
}

@Composable
private fun AppSettingsTab(
    state: YekunUiState,
    onEvent: (YekunUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "app_updates", contentType = "group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(
                    title = "Güncellemeler",
                    description = "GitHub Releases üzerinden sürüm denetimi ve kurulum"
                )
                UpdatesSettingsSection(
                    update = state.update,
                    showHeader = false,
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
        }

        item(key = "app_about", contentType = "group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(title = "Hakkında")
                SettingsGroupCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Yekün",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.keyContent
                            )
                            Text(
                                text = "Kişisel kasa ve bütçe takipçisi",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.chipUnselectedBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.chipUnselectedFg,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = colors.subtleBorder)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Gizlilik ve İnternet Kullanımı",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.keyContent
                        )
                        Text(
                            text = "İnternet yalnızca güncelleme denetimi, döviz çevirici " +
                                "kurları ve isteğe bağlı Google Drive yedeği için kullanılır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    titleColor: Color = YekunTheme.colors.keyContent
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = titleColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = YekunTheme.colors.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsGroupSubHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.keyContent,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = YekunTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, SettingsCardShape),
        content = content
    )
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
    val drive = state.driveBackupState

    SettingsGroupCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.keyContent,
                        maxLines = 1,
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (drive.driveConnected) {
                                colors.chipSelectedBg
                            } else {
                                colors.chipUnselectedBg
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (drive.driveConnected) "Bağlı" else "Bağlı değil",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (drive.driveConnected) {
                            colors.chipSelectedFg
                        } else {
                            colors.mutedText
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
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

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                }
            }
        }

        if (drive.driveConnected) {
            HorizontalDivider(thickness = 1.dp, color = colors.subtleBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !state.isDriveBusy, role = Role.Button, onClick = onDisconnect)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Bağlantıyı Kes",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error.copy(
                        alpha = if (state.isDriveBusy) 0.5f else 1f
                    ),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SafBackupSection(
    onSaveSafBackup: () -> Unit,
    onPickJsonImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Dosya Yedeği (JSON)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.keyContent,
                maxLines = 1,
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
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onPickJsonImport,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Icon(
                    imageVector = YekunIcons.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Dosyadan Geri Yükle (JSON)",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DataActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.chipUnselectedBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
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
                color = colors.keyContent,
                maxLines = 1,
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

@Composable
private fun DestructiveActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val errorColor = MaterialTheme.colorScheme.error

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(colors.elevatedCard)
            .border(1.dp, errorColor.copy(alpha = 0.35f), SettingsCardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(errorColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = errorColor,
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
                color = errorColor,
                maxLines = 1,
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

private fun LazyListScope.lazyTagGroup(
    keyPrefix: String,
    tags: List<Tag>,
    headerTitle: String?,
    cardBackground: Color,
    borderColor: Color,
    onEditTag: (Tag) -> Unit
) {
    if (headerTitle != null) {
        item(key = "${keyPrefix}_header", contentType = "tag_group_header") {
            SettingsGroupSubHeader(
                title = headerTitle,
                count = tags.size,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
    }

    itemsIndexed(
        items = tags,
        key = { _, tag -> "${keyPrefix}_tag_${tag.id}" },
        contentType = { _, _ -> "tag_row" }
    ) { index, tag ->
        val isFirst = index == 0
        val isLast = index == tags.lastIndex
        val cornerRadius = 20.dp
        val shape = RoundedCornerShape(
            topStart = if (isFirst) cornerRadius else 0.dp,
            topEnd = if (isFirst) cornerRadius else 0.dp,
            bottomStart = if (isLast) cornerRadius else 0.dp,
            bottomEnd = if (isLast) cornerRadius else 0.dp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(cardBackground, shape)
                .drawGroupedRowBorder(
                    isFirst = isFirst,
                    isLast = isLast,
                    cornerRadius = cornerRadius,
                    strokeColor = borderColor,
                    strokeWidth = 1.dp
                )
        ) {
            TagManagementRow(
                tag = tag,
                onClick = { onEditTag(tag) }
            )
            if (!isLast) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 44.dp),
                    thickness = 1.dp,
                    color = borderColor
                )
            }
        }
    }
}

private fun Modifier.drawGroupedRowBorder(
    isFirst: Boolean,
    isLast: Boolean,
    cornerRadius: Dp,
    strokeColor: Color,
    strokeWidth: Dp
): Modifier = drawBehind {
    val strokePx = strokeWidth.toPx()
    val half = strokePx / 2f
    val r = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    val d = r * 2f

    if (isFirst && isLast) {
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(half, half),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius((r - half).coerceAtLeast(0f)),
            style = Stroke(width = strokePx)
        )
        return@drawBehind
    }

    val arcSize = Size((d - strokePx).coerceAtLeast(0f), (d - strokePx).coerceAtLeast(0f))
    if (isFirst) {
        drawArc(
            color = strokeColor,
            startAngle = 180f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(half, half),
            size = arcSize,
            style = Stroke(width = strokePx)
        )
        drawLine(
            color = strokeColor,
            start = Offset(r, half),
            end = Offset(size.width - r, half),
            strokeWidth = strokePx
        )
        drawArc(
            color = strokeColor,
            startAngle = 270f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(size.width - d + half, half),
            size = arcSize,
            style = Stroke(width = strokePx)
        )
    }

    if (isLast) {
        drawArc(
            color = strokeColor,
            startAngle = 90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(half, size.height - d + half),
            size = arcSize,
            style = Stroke(width = strokePx)
        )
        drawLine(
            color = strokeColor,
            start = Offset(r, size.height - half),
            end = Offset(size.width - r, size.height - half),
            strokeWidth = strokePx
        )
        drawArc(
            color = strokeColor,
            startAngle = 0f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(size.width - d + half, size.height - d + half),
            size = arcSize,
            style = Stroke(width = strokePx)
        )
    }

    val yStart = if (isFirst) r else 0f
    val yEnd = if (isLast) size.height - r else size.height
    drawLine(
        color = strokeColor,
        start = Offset(half, yStart),
        end = Offset(half, yEnd),
        strokeWidth = strokePx
    )
    drawLine(
        color = strokeColor,
        start = Offset(size.width - half, yStart),
        end = Offset(size.width - half, yEnd),
        strokeWidth = strokePx
    )
}

@Composable
private fun TagManagementRow(
    tag: Tag,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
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
private fun SettingsCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.chipUnselectedBg)
            .then(
                if (colors.isOled) {
                    Modifier.border(1.dp, colors.subtleBorder, CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.Button, onClick = onClick),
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

@Composable
private fun ThemeSelectorRows(
    selectedMode: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
    ) {
        AppThemeMode.entries.forEachIndexed { index, mode ->
            val selected = selectedMode == mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(mode) }
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ThemeSwatch(mode = mode)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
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
                            contentDescription = "Seçili tema",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            if (index < AppThemeMode.entries.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 62.dp),
                    thickness = 1.dp,
                    color = colors.subtleBorder
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatch(
    mode: AppThemeMode,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val scheme = MaterialTheme.colorScheme
    val (bgColor, accentColor) = when (mode) {
        AppThemeMode.BUCKWHEAT_LIGHT -> Color(0xFFF6F7EE) to Color(0xFF3E6B4C)
        AppThemeMode.OLED_DARK -> Color(0xFF000000) to Color(0xFF18E299)
        AppThemeMode.SYSTEM_DYNAMIC -> scheme.surfaceContainerHigh to scheme.primary
    }

    Canvas(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .border(1.dp, colors.subtleBorder, CircleShape)
    ) {
        drawRect(color = bgColor)
        drawArc(
            color = accentColor,
            startAngle = -45f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = YekunTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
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
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.keyContent,
                maxLines = 1,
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
            enabled = enabled,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.chipSelectedFg,
                checkedTrackColor = colors.chipSelectedBg,
                checkedBorderColor = colors.chipSelectedBg
            )
        )
    }
}

@Composable
private fun CurrencySelectorSection(
    selected: CurrencyOption,
    onSelect: (CurrencyOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Para Birimi",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.keyContent,
                maxLines = 1
            )
            Text(
                text = selected.label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 42.dp)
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
