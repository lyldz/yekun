package com.lyldz.yekun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.BuildConfig
import com.lyldz.yekun.ui.icons.YekunIcons
import com.lyldz.yekun.ui.theme.YekunTheme
import kotlin.math.roundToInt

internal fun formatCurrentVersion(): String =
    "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

internal fun formatLatestVersion(name: String?): String? =
    name?.removePrefix("v")?.takeIf { it.isNotBlank() }?.let { "v$it" }

internal fun updateProgressPercent(progress: Float): Int =
    (progress.coerceIn(0f, 1f) * 100f).roundToInt()

/** Şerit yeni sürüm mevcutken, indirme hatasında veya kuruluma hazırken görünür. */
internal fun shouldShowUpdateBanner(state: UpdateUiState): Boolean =
    state.showBanner &&
        (state.phase == UpdatePhase.AVAILABLE ||
            state.phase == UpdatePhase.ERROR ||
            state.phase == UpdatePhase.READY_TO_INSTALL)

/**
 * P-10: VM/repo'dan gelebilecek ham İngilizce/teknik istisna metinlerini
 * kullanıcıya sade Türkçe mesaja çevirir; anlaşılır Türkçe mesajlar korunur.
 */
private val TechnicalUpdateErrorPattern = Regex(
    "(?i)(exception|unable to resolve|failed to|timeout|timed out|socket|ssl|" +
        "unknownhost|connectexception|serialization|eof|broken pipe|unexpected end|http\\s*\\d{3})"
)

internal fun friendlyUpdateError(message: String?): String {
    val raw = message?.trim().orEmpty()
    return if (raw.isEmpty() || TechnicalUpdateErrorPattern.containsMatchIn(raw)) {
        "Güncelleme işlemi tamamlanamadı. İnternet bağlantınızı kontrol edip tekrar deneyin."
    } else {
        raw
    }
}

/**
 * Ana ekranın üst kartı ile tuş takımı arasında yer alan, modal olmayan
 * güncelleme bilgi şeridi. Yerleşimde yer kaplar; tuş takımının veya
 * snackbar'ın üstüne binmez.
 */
@Composable
fun UpdateBanner(
    state: UpdateUiState,
    onDetails: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!shouldShowUpdateBanner(state)) return
    val colors = YekunTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val latest = formatLatestVersion(state.latestVersionName) ?: return
    val fontScale = LocalDensity.current.fontScale

    // U-20: 320/360 dp ve büyük yazı tipinde bilgi sütunu iki `TextButton` ile ezilmez;
    // butonlar ikinci satıra iner, bilgi tam genişlik alır.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        val stacked = maxWidth < 350.dp || fontScale > 1.15f
        val containerModifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedCard)
            .border(1.dp, colors.subtleBorder, shape)
        if (stacked) {
            Column(
                modifier = containerModifier.padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 4.dp
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                UpdateBannerInfo(
                    state = state,
                    latest = latest,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDetails) {
                        Text(
                            text = if (state.phase == UpdatePhase.READY_TO_INSTALL) "Kur" else "Ayrıntılar",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(text = "Daha sonra", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            Row(
                modifier = containerModifier.padding(
                    start = 12.dp,
                    end = 4.dp,
                    top = 6.dp,
                    bottom = 6.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UpdateBannerInfo(
                    state = state,
                    latest = latest,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDetails) {
                    Text(
                        text = if (state.phase == UpdatePhase.READY_TO_INSTALL) "Kur" else "Ayrıntılar",
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(text = "Daha sonra", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun UpdateBannerInfo(
    state: UpdateUiState,
    latest: String,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val isError = state.phase == UpdatePhase.ERROR
    val isReady = state.phase == UpdatePhase.READY_TO_INSTALL
    val title = when {
        isError -> "Güncelleme tamamlanamadı: $latest"
        isReady -> "Güncelleme kuruluma hazır: $latest"
        else -> "Yeni sürüm mevcut: $latest"
    }
    val subtitle = when {
        isError -> friendlyUpdateError(state.errorMessage)
        isReady -> "Kurulumu başlatmak için Kur'a dokunun"
        else -> "Sizde ${formatCurrentVersion()}"
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = YekunIcons.Download,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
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
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun UpdateReleaseNotesDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onInstallReady: () -> Unit,
    onCancelDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val latest = formatLatestVersion(state.latestVersionName) ?: formatCurrentVersion()
    val notes = state.releaseNotes.trim()
    val isBusy = state.phase == UpdatePhase.DOWNLOADING || state.phase == UpdatePhase.VERIFYING
    val isReady = state.phase == UpdatePhase.READY_TO_INSTALL
    val canDownload = state.phase == UpdatePhase.AVAILABLE || state.phase == UpdatePhase.ERROR

    AlertDialog(
        modifier = modifier,
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = "Güncelleme · $latest",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            // U-19: Uzun sürüm notları ve fontScale 2.0'da alt butonların kırpılmaması
            // için dialog içeriği sınırlı yükseklikte kaydırılır.
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Mevcut sürüm: ${formatCurrentVersion()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                if (notes.isNotEmpty()) {
                    Text(
                        text = markdownToPlainText(notes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.keyContent
                    )
                } else {
                    Text(
                        text = "Bu sürüm için sürüm notu paylaşılmadı.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText
                    )
                }
                if (isBusy) {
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
                            text = if (state.phase == UpdatePhase.VERIFYING) {
                                "SHA-256 doğrulanıyor..."
                            } else {
                                "İndiriliyor... %${updateProgressPercent(state.progress)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                }
                state.errorMessage?.takeIf { state.phase == UpdatePhase.ERROR }?.let { message ->
                    Text(
                        // P-10: ham teknik hata metni kullanıcıya sade Türkçe gösterilir.
                        text = friendlyUpdateError(message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (isReady) {
                    Text(
                        text = "İndirme doğrulandı. Kurulum sistem ekranında imza uyuşmazlığı " +
                            "gibi bir nedenle başarısız olursa eski sürümü kaldırıp tekrar deneyin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            }
        },
        confirmButton = {
            when {
                isReady -> Button(onClick = onInstallReady) {
                    Text("Kurulumu Başlat", fontWeight = FontWeight.SemiBold)
                }
                canDownload -> Button(onClick = onDownloadAndInstall) {
                    Text(
                        text = if (state.phase == UpdatePhase.ERROR) "Yeniden Dene" else "İndir ve Kur",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        dismissButton = {
            if (isBusy) {
                TextButton(onClick = onCancelDownload) {
                    Text("İptal")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Daha sonra")
                }
            }
        }
    )
}

/** GitHub release body'sindeki temel Markdown işaretlerini sade metne çevirir. */
fun markdownToPlainText(markdown: String): String = markdown
    .lineSequence()
    .map { line ->
        line
            .replace(Regex("^#{1,6}\\s*"), "")
            .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
            .replace(Regex("__(.+?)__"), "$1")
            .replace(Regex("`(.+?)`"), "$1")
            .replace(Regex("^\\s*[-*]\\s+"), "• ")
            .trim()
    }
    .joinToString("\n")
    .replace(Regex("\n{3,}"), "\n\n")
    .trim()
