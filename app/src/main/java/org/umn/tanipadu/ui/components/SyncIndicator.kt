package org.umn.tanipadu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.umn.tanipadu.data.sync.SyncStatus
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.Tone

val LocalPendingOrders = staticCompositionLocalOf<Set<String>> { emptySet() }
val LocalPendingDeliveries = staticCompositionLocalOf<Set<String>> { emptySet() }

@Composable
fun PendingSyncLabel() {
    Text("Menunggu sinkron", color = TaniTheme.colors.warning.onContainer, style = MaterialTheme.typography.labelMedium)
}

private fun SyncStatus.butuhPerhatian() = this is SyncStatus.Offline || this is SyncStatus.Pending || this is SyncStatus.Failed

@Composable
fun syncText(status: SyncStatus): Pair<String, Tone> = when (status) {
    SyncStatus.Local -> "Tersimpan di HP" to TaniTheme.colors.neutral
    SyncStatus.Loading -> "Menyiapkan data" to TaniTheme.colors.info
    SyncStatus.Syncing -> "Mengirim perubahan" to TaniTheme.colors.info
    is SyncStatus.Pending -> "Menunggu sinkron (${status.count})" to TaniTheme.colors.warning
    is SyncStatus.Offline -> (if (status.pending == 0) "Offline" else "Offline · ${status.pending} menunggu sinkron") to TaniTheme.colors.warning
    is SyncStatus.Synced -> {
        val time = Instant.ofEpochMilli(status.last).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH.mm"))
        "Tersinkron $time" to TaniTheme.colors.success
    }
    is SyncStatus.Failed -> "Gagal sinkron, dicoba lagi otomatis" to TaniTheme.colors.danger
}

@Composable
fun rememberSyncBannerVisible(status: SyncStatus): Boolean {
    var adaAntrean by remember { mutableStateOf(false) }
    var baruSelesai by remember { mutableStateOf(false) }
    LaunchedEffect(status::class) {
        when {
            status.butuhPerhatian() -> { adaAntrean = true; baruSelesai = false }
            status is SyncStatus.Synced && adaAntrean -> {
                adaAntrean = false
                baruSelesai = true
                delay(2_000)
                baruSelesai = false
            }
            status !is SyncStatus.Syncing -> adaAntrean = false
        }
    }
    return status.butuhPerhatian() || (status is SyncStatus.Syncing && adaAntrean) || (status is SyncStatus.Synced && baruSelesai)
}

@Composable
fun SyncIndicator(status: SyncStatus, visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible, modifier, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val (text, tone) = syncText(status)
        Box(Modifier.fillMaxWidth().background(tone.container).statusBarsPadding().padding(horizontal = 24.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(tone.main))
                Spacer(Modifier.width(8.dp))
                Text(text, style = MaterialTheme.typography.labelMedium, color = tone.onContainer)
            }
        }
    }
}

@Composable
fun SyncStatusRow(status: SyncStatus, modifier: Modifier = Modifier) {
    val (text, tone) = syncText(status)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(tone.main))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
