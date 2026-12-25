package org.umn.tanipadu.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.umn.tanipadu.data.*
import org.umn.tanipadu.ui.components.*
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.Tone
import org.umn.tanipadu.util.angka
import org.umn.tanipadu.util.persenBertanda
import org.umn.tanipadu.util.rupiahSingkat
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MonthlyVolume(val label: String, val volume: Int)
data class CommodityDemand(val name: String, val count: Int, val percentage: Int = 0)
data class AnalyticsUi(
    val loading: Boolean = true,
    val transactions: Int = 0,
    val volume: Int = 0,
    val users: Int = 0,
    val average: Long = 0,
    val growth: Double? = null,
    val months: List<MonthlyVolume> = emptyList(),
    val demand: List<CommodityDemand> = emptyList(),
)

class AdminAnalyticsViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val formatter = DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("id-ID"))
    private val transactions = combine(repo.interests, repo.deliveries, repo.offers) { interests, deliveries, offers ->
        Triple(interests, deliveries, offers.associateBy { it.id })
    }
    val state: StateFlow<AnalyticsUi> = combine(transactions, repo.profiles, repo.initialLoading) { (interests, deliveries, offers), users, loading ->
        val currentMonth = YearMonth.from(SampleData.today)
        val oldest = currentMonth.minusMonths(5)
        val completed = interests.filter { it.status == OrderStatus.SELESAI }.associateBy { it.id }
        val completedByMonth = deliveries.mapNotNull { delivery ->
            if (delivery.status != DeliveryStatus.TERKIRIM) return@mapNotNull null
            val month = delivery.tanggalTerkirim?.let(YearMonth::from) ?: return@mapNotNull null
            if (month < oldest || month > currentMonth) return@mapNotNull null
            val order = completed[delivery.interestId] ?: return@mapNotNull null
            val volume = if (repo.commodity(delivery.komoditasId).satuan == "kg") order.jumlah else 0
            month to (order to volume)
        }.distinctBy { it.second.first.id }.groupBy({ it.first }, { it.second })
        val months = (5 downTo 0).map { offset ->
            val month = currentMonth.minusMonths(offset.toLong())
            MonthlyVolume(month.format(formatter).replace(".", "").replaceFirstChar(Char::uppercase), completedByMonth[month].orEmpty().sumOf { it.second })
        }
        val previous = months[months.lastIndex - 1].volume
        val demand = interests.filter { it.status != OrderStatus.DIBATALKAN && it.status != OrderStatus.DITOLAK }
            .mapNotNull { order -> (offers[order.offerId] ?: repo.orderOffer(order.offerId))?.komoditasId }
            .groupingBy { it }.eachCount().map { (id, count) -> CommodityDemand(repo.commodity(id).nama, count) }.sortedByDescending { it.count }
        val demandTotal = demand.sumOf { it.count }
        val percentages = demand.map { it.count * 100 / demandTotal }.toMutableList()
        if (percentages.isNotEmpty()) {
            val remainder = 100 - percentages.sum()
            demand.indices.sortedByDescending { demand[it].count * 100 % demandTotal }.take(remainder).forEach { percentages[it]++ }
        }
        val demandWithPercentages = demand.mapIndexed { index, item -> item.copy(percentage = percentages[index]) }
        val settled = completedByMonth.values.flatten().map { it.first }
        AnalyticsUi(loading, settled.size, months.sumOf { it.volume }, users.count { it.peran != null && it.peran != Role.ADMIN },
            if (settled.isEmpty()) 0 else settled.sumOf { it.totalBarang } / settled.size,
            if (previous == 0) null else (months.last().volume - previous) * 100.0 / previous, months, demandWithPercentages)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUi())

}

@Composable
fun AdminAnalyticsScreen(vm: AdminAnalyticsViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    AnalyticsContent(s)
}

@Composable
private fun AnalyticsContent(s: AnalyticsUi) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Analitik Pasar")
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (s.loading) item { ListSkeleton(3, 64.dp) }
            else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnalyticsStat(s.transactions.angka(), "Selesai · 6 bulan", Icons.Outlined.Receipt, TaniTheme.colors.success, Modifier.weight(1f))
                        AnalyticsStat("${s.volume.angka()} kg", "Volume · 6 bulan", Icons.Outlined.Inventory2, TaniTheme.colors.info, Modifier.weight(1f), s.growth?.persenBertanda())
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnalyticsStat(s.users.angka(), "Pengguna terdaftar", Icons.Outlined.People, TaniTheme.colors.admin, Modifier.weight(1f))
                        AnalyticsStat(if (s.transactions > 0) s.average.rupiahSingkat() else "—", "Rata-rata · 6 bulan", Icons.AutoMirrored.Outlined.TrendingUp, TaniTheme.colors.warning, Modifier.weight(1f))
                    }
                }
                item {
                    TaniCard(contentPadding = PaddingValues(16.dp)) {
                        Text("Volume transaksi 6 bulan", style = MaterialTheme.typography.titleSmall)
                        Row(Modifier.fillMaxWidth().height(164.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                            val max = s.months.maxOfOrNull { it.volume }?.coerceAtLeast(1) ?: 1
                            s.months.forEachIndexed { index, month ->
                                Column(Modifier.weight(1f).semantics { contentDescription = "${month.label}: ${month.volume} kilogram" }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(month.volume.angka(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Box(Modifier.widthIn(max = 32.dp).fillMaxWidth().height((100f * month.volume / max).dp).clip(MaterialTheme.shapes.extraSmall).background(if (index == s.months.lastIndex) MaterialTheme.colorScheme.primary else TaniTheme.colors.success.container))
                                    Text(month.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                item {
                    SectionTitle("Komoditas paling diminati")
                    if (s.demand.isEmpty()) EmptyState("Belum ada permintaan", "")
                    else TaniCard(contentPadding = PaddingValues(16.dp)) {
                        s.demand.take(5).forEachIndexed { index, demand ->
                            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                InitialsAvatar("${index + 1}", 28.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(demand.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${demand.count} pengajuan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Pill("${demand.percentage}%", TaniTheme.colors.success)
                            }
                            if (index < s.demand.take(5).lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                item {
                    ReportExportButton()
                    Text(
                        "Berisi semua pesanan: komoditas, penjual, pembeli, harga, status kirim, dan ulasan. Bisa dibuka di Excel atau Google Sheets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                item {
                    SectionTitle("Distribusi permintaan")
                    if (s.demand.isNotEmpty()) TaniCard(contentPadding = PaddingValues(16.dp)) {
                        val tones = listOf(TaniTheme.colors.success, TaniTheme.colors.danger, TaniTheme.colors.admin, TaniTheme.colors.warning, TaniTheme.colors.info, TaniTheme.colors.logistik)
                        Row(Modifier.fillMaxWidth().height(14.dp).clip(MaterialTheme.shapes.extraLarge)) {
                            s.demand.forEachIndexed { index, demand -> Box(Modifier.weight(demand.count.toFloat()).fillMaxHeight().background(tones[index % tones.size].main)) }
                        }
                        Spacer(Modifier.height(10.dp))
                        s.demand.forEachIndexed { index, demand ->
                            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(MaterialTheme.shapes.extraLarge).background(tones[index % tones.size].main))
                                Spacer(Modifier.width(8.dp))
                                Text(demand.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text("${demand.percentage}%", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStat(value: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tone: Tone, modifier: Modifier, change: String? = null) {
    TaniCard(modifier, contentPadding = PaddingValues(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconBadge(icon, tone, 34.dp)
            if (change != null) Pill(change, if (change.startsWith("-")) TaniTheme.colors.danger else TaniTheme.colors.success)
        }
        Text(value, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
