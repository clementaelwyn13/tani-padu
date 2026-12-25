package org.umn.tanipadu.ui.screens.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.Delivery
import org.umn.tanipadu.data.DeliveryStatus
import org.umn.tanipadu.data.Interest
import org.umn.tanipadu.data.Profile
import org.umn.tanipadu.data.SampleData
import org.umn.tanipadu.data.TaniRepository
import org.umn.tanipadu.util.sedang
import org.umn.tanipadu.ui.components.EmptyState
import org.umn.tanipadu.ui.components.InfoBanner
import org.umn.tanipadu.ui.components.ListSkeleton
import org.umn.tanipadu.ui.components.LocalSnackbar
import org.umn.tanipadu.ui.components.MapPin
import org.umn.tanipadu.ui.components.Pill
import org.umn.tanipadu.ui.components.ScreenHeader
import org.umn.tanipadu.ui.components.SegmentedTabs
import org.umn.tanipadu.ui.components.SoftButton
import org.umn.tanipadu.ui.components.StarRow
import org.umn.tanipadu.ui.components.SummaryRow
import org.umn.tanipadu.ui.components.TaniCard
import org.umn.tanipadu.ui.components.TaniMap
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.Tone

enum class AdminDeliveryTab(val label: String, val statuses: Set<DeliveryStatus>) {
    BERJALAN("Berjalan", setOf(DeliveryStatus.MENUNGGU_DIJEMPUT, DeliveryStatus.DALAM_PERJALANAN)),
    SELESAI("Terkirim", setOf(DeliveryStatus.TERKIRIM)),
    BATAL("Dibatalkan", setOf(DeliveryStatus.DIBATALKAN)),
}

data class AdminDeliveryItem(val delivery: Delivery, val mitra: Profile?, val komoditas: String, val order: Interest?)

data class AdminDeliveriesUi(
    val loading: Boolean = true,
    val tab: AdminDeliveryTab = AdminDeliveryTab.BERJALAN,
    val items: List<AdminDeliveryItem> = emptyList(),
    val counts: Map<AdminDeliveryTab, Int> = emptyMap(),
    val selectedId: String? = null,
    val onTheWay: Int = 0,
    val waiting: Int = 0,
) {
    val selected: AdminDeliveryItem? get() = items.firstOrNull { it.delivery.id == selectedId }
}

class AdminDeliveriesViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val ui = MutableStateFlow(AdminDeliveriesUi())
    val state: StateFlow<AdminDeliveriesUi> = combine(ui, repo.deliveries, repo.profiles, repo.interests, repo.initialLoading) { u, deliveries, profiles, interests, loading ->
        val all = deliveries.map { d ->
            AdminDeliveryItem(d, profiles.firstOrNull { it.id == d.mitraId }, repo.commodity(d.komoditasId).nama, interests.firstOrNull { it.id == d.interestId })
        }
        u.copy(
            loading = loading,
            items = all.filter { it.delivery.status in u.tab.statuses }.sortedWith(
                compareBy<AdminDeliveryItem> { it.delivery.status != DeliveryStatus.DALAM_PERJALANAN }.thenBy { it.delivery.tanggalJemput },
            ),
            counts = AdminDeliveryTab.entries.associateWith { t -> all.count { it.delivery.status in t.statuses } },
            onTheWay = deliveries.count { it.status == DeliveryStatus.DALAM_PERJALANAN },
            waiting = deliveries.count { it.status == DeliveryStatus.MENUNGGU_DIJEMPUT },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminDeliveriesUi())

    fun setTab(tab: AdminDeliveryTab) = ui.update { it.copy(tab = tab, selectedId = null) }
    fun select(id: String?) = ui.update { it.copy(selectedId = id) }
}

@Composable
private fun deliveryTone(status: DeliveryStatus): Tone = when (status) {
    DeliveryStatus.MENUNGGU_DIJEMPUT -> TaniTheme.colors.warning
    DeliveryStatus.DALAM_PERJALANAN -> TaniTheme.colors.info
    DeliveryStatus.TERKIRIM -> TaniTheme.colors.success
    DeliveryStatus.DIBATALKAN -> TaniTheme.colors.neutral
}

@Composable
fun AdminDeliveriesScreen(onBack: () -> Unit, vm: AdminDeliveriesViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Pengiriman", "${s.onTheWay} diantar · ${s.waiting} menunggu dijemput", onBack = onBack)
        SegmentedTabs(
            AdminDeliveryTab.entries.map { "${it.label} (${s.counts[it] ?: 0})" },
            AdminDeliveryTab.entries.indexOf(s.tab),
            { vm.setTab(AdminDeliveryTab.entries[it]) },
            Modifier.padding(horizontal = 24.dp),
        )
        LazyColumn(contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when {
                s.loading -> item { ListSkeleton(3, 56.dp) }
                s.items.isEmpty() -> item { EmptyState("Tidak ada pengiriman di sini", "", Icons.Outlined.LocalShipping) }
                else -> items(s.items, key = { it.delivery.id }) { item -> AdminDeliveryCard(item) { vm.select(item.delivery.id) } }
            }
        }
    }
    s.selected?.let { AdminDeliverySheet(it) { vm.select(null) } }
}

@Composable
private fun AdminDeliveryCard(item: AdminDeliveryItem, onClick: () -> Unit) {
    val d = item.delivery
    TaniCard(onClick = onClick, chevron = true, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${d.kode} · ${item.komoditas}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Pill(d.status.label, deliveryTone(d.status))
        }
        Text("${d.dari} → ${d.ke} · ${d.jumlah}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        Text(
            "Mitra: ${item.mitra?.nama ?: "Belum ada mitra"}" + (d.posisiWaktu?.takeIf { d.status == DeliveryStatus.DALAM_PERJALANAN }?.let { " · posisi $it" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminDeliverySheet(item: AdminDeliveryItem, onDismiss: () -> Unit) {
    val d = item.delivery
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${d.kode} · ${item.komoditas}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Pill(d.status.label, deliveryTone(d.status))
            }
            Spacer(Modifier.height(14.dp))
            val lat = d.posisiLat
            val lng = d.posisiLng
            if (d.status == DeliveryStatus.DALAM_PERJALANAN) {
                if (lat != null && lng != null) {
                    TaniMap(200.dp, listOf(MapPin("mitra", "Mitra · ${item.mitra?.nama.orEmpty()}", lat, lng, TaniTheme.colors.pinMitra)))
                    Text("Posisi terakhir pukul ${d.posisiWaktu.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
                } else {
                    InfoBanner("Mitra belum mengirim posisi.", TaniTheme.colors.neutral, Icons.Outlined.LocationOn, Modifier.padding(bottom = 14.dp))
                }
            }
            TaniCard {
                SummaryRow("Mitra", item.mitra?.nama ?: "Belum ada mitra")
                SummaryRow("Penjual", d.penjual)
                SummaryRow("Pembeli", d.pembeli)
                SummaryRow("Rute", "${d.dari} → ${d.ke}")
                SummaryRow("Jumlah", d.jumlah)
                SummaryRow("Jadwal jemput", d.tanggalJemput.sedang())
                if (d.waktuJemput.isNotBlank()) SummaryRow("Dijemput", d.waktuJemput)
                if (d.waktuTerkirim.isNotBlank()) SummaryRow("Terkirim", d.waktuTerkirim)
                if (d.alasanBatal.isNotBlank()) SummaryRow("Alasan batal", d.alasanBatal)
                if (d.alasanGagal.isNotBlank()) SummaryRow("Gagal antar", d.alasanGagal)
            }
            item.order?.ulasan?.bintangMitra?.let { stars ->
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Nilai pengantaran", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    StarRow(stars)
                }
            }
        }
    }
}

private fun csv(value: Any?): String {
    val text = value?.toString().orEmpty()
    return if (text.any { it == ',' || it == '"' || it == '\n' }) "\"" + text.replace("\"", "\"\"") + "\"" else text
}

internal fun transactionReport(repo: TaniRepository): String = buildString {
    appendLine("ID,Komoditas,Penawaran,Penjual,Pembeli,Jumlah,Satuan,Harga,Total barang,Ongkir,Status,Dibayar,Tanggal butuh,Kode kirim,Mitra,Status kirim,Bintang penjual,Bintang mitra,Komentar")
    repo.interests.value.forEach { i ->
        val offer = repo.orderOffer(i.offerId)
        val commodity = offer?.let { repo.commodity(it.komoditasId) }
        val d = repo.deliveries.value.firstOrNull { it.interestId == i.id }
        val row = listOf(
            i.id, commodity?.nama, offer?.judul, offer?.let { repo.sellerOf(it)?.namaTampil }, repo.profile(i.pembeliId)?.namaTampil,
            i.jumlah, commodity?.satuan, i.hargaTawar, i.totalBarang, i.ongkir, i.status.label, if (i.dibayar) "Ya" else "Tidak",
            i.tanggalButuh, d?.kode, d?.mitraId?.let(repo::profile)?.nama, d?.status?.label,
            i.ulasan?.bintangPenjual, i.ulasan?.bintangMitra, i.ulasan?.komentar,
        )
        appendLine(row.joinToString(",") { csv(it) })
    }
}

@Composable
fun ReportExportButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var exporting by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        exporting = true
        scope.launch {
            val message = try {
                val report = transactionReport(AppGraph.repository)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(("\uFEFF" + report).toByteArray()) }
                        ?: throw java.io.IOException()
                }
                "Laporan tersimpan"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                "Laporan belum bisa disimpan. Coba lagi."
            }
            exporting = false
            snackbar.showSnackbar(message)
        }
    }
    SoftButton(
        if (exporting) "Menyimpan laporan…" else "Unduh laporan transaksi (CSV)",
        { if (!exporting) launcher.launch("laporan-tani-padu-${SampleData.today}.csv") },
        modifier,
        icon = Icons.Outlined.FileDownload,
    )
}
