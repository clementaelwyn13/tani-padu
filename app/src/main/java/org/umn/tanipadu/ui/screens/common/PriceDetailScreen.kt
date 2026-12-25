package org.umn.tanipadu.ui.screens.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.PricePoint
import org.umn.tanipadu.data.PriceSource
import org.umn.tanipadu.data.PriceSummary
import org.umn.tanipadu.data.hasSameBasis
import org.umn.tanipadu.data.Role
import org.umn.tanipadu.data.TaniRepository
import org.umn.tanipadu.ui.components.AnimatedValueText
import org.umn.tanipadu.ui.components.CommodityImage
import org.umn.tanipadu.ui.components.HargaStatus
import org.umn.tanipadu.ui.components.InfoBanner
import org.umn.tanipadu.ui.components.PriceChart
import org.umn.tanipadu.ui.components.AdilLabel
import org.umn.tanipadu.ui.components.PriceForecastCaption
import org.umn.tanipadu.ui.components.PriceRangeBar
import org.umn.tanipadu.ui.components.PriceNote
import org.umn.tanipadu.ui.components.PriceSourceCaption
import org.umn.tanipadu.ui.components.PriceWeekTrend
import org.umn.tanipadu.ui.components.PrimaryButton
import org.umn.tanipadu.ui.components.ScreenHeader
import org.umn.tanipadu.ui.components.SectionTitle
import org.umn.tanipadu.ui.components.SkeletonBox
import org.umn.tanipadu.ui.components.TaniCard
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.angka
import org.umn.tanipadu.util.rupiah
import org.umn.tanipadu.util.sedang

data class PriceDetailUi(
    val loading: Boolean = false,
    val error: String? = null,
    val summary: PriceSummary? = null,
    val horizon: Int = 7,
    val role: Role? = null,
    val activeOffers: Int = 0,
    val sellers: Int = 0,
) {
    val month: List<PricePoint> get() = summary?.let { price ->
        price.riwayat.filter { it.tanggal >= price.terbaru.tanggal.minusDays(29) }
    }.orEmpty()
}

class PriceDetailViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val komoditasId: String = checkNotNull(savedStateHandle["komoditasId"])
    private val ui = MutableStateFlow(PriceDetailUi())

    val state: StateFlow<PriceDetailUi> = combine(ui, repo.currentUserId, repo.offers, repo.hargaState) { u, id, offers, feed ->
        val active = offers.filter { it.komoditasId == komoditasId && repo.offerAvailable(it) }
        u.copy(
            loading = feed.loading,
            error = feed.error,
            summary = feed.summaries.firstOrNull { it.commodity.id == komoditasId },
            role = id?.let(repo::profile)?.peran,
            activeOffers = active.size,
            sellers = active.map { it.penjualId }.distinct().size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PriceDetailUi())

    fun setHorizon(h: Int) = ui.update { it.copy(horizon = h) }
}

@Composable
fun PriceDetailScreen(
    onBack: () -> Unit,
    onSell: (String) -> Unit,
    onMarket: (String) -> Unit,
    vm: PriceDetailViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val summary = s.summary
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(summary?.commodity?.nama ?: "Detail Harga", onBack = onBack)
        HargaStatus(s.loading, s.error, Modifier.padding(horizontal = 24.dp))
        if (summary == null) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SkeletonBox(Modifier.fillMaxWidth(), 96.dp)
                SkeletonBox(Modifier.fillMaxWidth(), 260.dp)
                SkeletonBox(Modifier.fillMaxWidth(), 80.dp)
            }
            return@Column
        }
        val c = summary.commodity
        val month = s.month
        val shown = month.filter { it.tanggal >= summary.terbaru.tanggal.minusDays(if (s.horizon == 7) 13L else 29L) }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            TaniCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CommodityImage(c.gambar, 56.dp, source = c.gambarUrl)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        AdilLabel()
                        AnimatedValueText("${summary.hargaHariIni.rupiah()}/${c.satuan}", style = MaterialTheme.typography.headlineSmall.angka())
                    }
                    PriceWeekTrend(summary)
                }
                PriceSourceCaption(summary, Modifier.padding(top = 10.dp), detail = true)
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pergerakan harga", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    SingleChoiceSegmentedButtonRow {
                        listOf(7, 30).forEachIndexed { i, h ->
                            SegmentedButton(
                                selected = s.horizon == h,
                                onClick = { vm.setHorizon(h) },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                                icon = {},
                                label = { Text("$h hari", style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                PriceChart(shown, summary.forecast(s.horizon))
                PriceForecastCaption(summary, s.horizon, Modifier.padding(top = 12.dp))
            }
            val stats = month.filter { it.hasSameBasis(summary.terbaru) }
            SectionTitle("Posisi harga hari ini")
            TaniCard {
                PriceRangeBar(stats, summary.hargaHariIni)
            }
            SectionTitle("7 hari terakhir")
            TaniCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                val week = month.filter { it.tanggal >= summary.terbaru.tanggal.minusDays(7) }
                val rows = week.zipWithNext().asReversed()
                rows.forEachIndexed { i, (prev, p) ->
                    val diff = if (p.hasSameBasis(prev)) p.harga - prev.harga else 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.tanggal.sedang(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(p.harga.rupiah(), style = MaterialTheme.typography.titleSmall.angka())
                        Text(
                            when {
                                diff > 0 -> "+${diff.rupiah().removePrefix("Rp")}"
                                diff < 0 -> "-${(-diff).rupiah().removePrefix("Rp")}"
                                else -> "tetap"
                            },
                            style = MaterialTheme.typography.labelMedium.angka(),
                            color = when {
                                diff > 0 -> TaniTheme.colors.success.main
                                diff < 0 -> TaniTheme.colors.danger.main
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(72.dp),
                        )
                    }
                    if (i < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            if (s.activeOffers > 0) {
                PriceNote(
                    "${s.activeOffers} penjualan ${c.namaPendek.lowercase()} aktif di Pasar dari ${s.sellers} Gapoktan",
                    Modifier.padding(top = 12.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
        }
        when (s.role) {
            Role.PENJUAL -> Box(Modifier.navigationBarsPadding().padding(24.dp)) {
                PrimaryButton("Jual Panen ${c.namaPendek}", { onSell(c.id) }, icon = Icons.Filled.Add)
            }
            Role.PEMBELI -> Box(Modifier.navigationBarsPadding().padding(24.dp)) {
                PrimaryButton(
                    if (s.activeOffers > 0) "Cari ${c.namaPendek} di Pasar" else "Buka Pasar",
                    { onMarket(c.id) },
                    icon = Icons.Outlined.Search,
                )
            }
            else -> Unit
        }
    }
}
