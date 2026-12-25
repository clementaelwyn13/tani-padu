package org.umn.tanipadu.ui.screens.buyer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalTime
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.DeliveryStatus
import org.umn.tanipadu.data.OrderStatus
import org.umn.tanipadu.data.OrderTab
import org.umn.tanipadu.ui.components.LocalPendingOrders
import org.umn.tanipadu.ui.components.PendingSyncLabel
import org.umn.tanipadu.ui.components.AnimatedValueText
import org.umn.tanipadu.ui.components.CommodityImage
import org.umn.tanipadu.ui.components.ConfirmSheet
import org.umn.tanipadu.ui.components.DateField
import org.umn.tanipadu.ui.components.EmptyState
import org.umn.tanipadu.ui.components.FieldLabel
import org.umn.tanipadu.ui.components.MapPin
import org.umn.tanipadu.ui.components.MapLegend
import org.umn.tanipadu.ui.components.RatingBadge
import org.umn.tanipadu.ui.components.StarPicker
import org.umn.tanipadu.ui.components.StarRow
import org.umn.tanipadu.ui.components.teks
import org.umn.tanipadu.ui.components.TaniMap
import org.umn.tanipadu.ui.components.ratingLabel
import org.umn.tanipadu.ui.components.HargaStatus
import org.umn.tanipadu.ui.components.HeroHeader
import org.umn.tanipadu.ui.components.InfoBanner
import org.umn.tanipadu.ui.components.InitialsAvatar
import org.umn.tanipadu.ui.components.KendalaInfo
import org.umn.tanipadu.ui.components.KendalaLink
import org.umn.tanipadu.ui.components.ListSkeleton
import org.umn.tanipadu.ui.components.MessageEffect
import org.umn.tanipadu.ui.components.MitraContact
import org.umn.tanipadu.ui.components.OutlinedToneButton
import org.umn.tanipadu.ui.components.PaymentInfo
import org.umn.tanipadu.ui.components.Pill
import org.umn.tanipadu.ui.components.PriceChart
import org.umn.tanipadu.ui.components.PriceForecastCaption
import org.umn.tanipadu.ui.components.PriceNote
import org.umn.tanipadu.ui.components.PriceSourceCaption
import org.umn.tanipadu.ui.components.PriceWeekTrend
import org.umn.tanipadu.data.PriceSource
import org.umn.tanipadu.ui.components.PrimaryButton
import org.umn.tanipadu.ui.components.QuantityField
import org.umn.tanipadu.ui.components.ReasonOption
import org.umn.tanipadu.ui.components.ScreenHeader
import org.umn.tanipadu.ui.components.SecondaryButton
import org.umn.tanipadu.ui.components.SectionTitle
import org.umn.tanipadu.ui.components.SegmentedTabs
import org.umn.tanipadu.ui.components.SkeletonBox
import org.umn.tanipadu.ui.components.SmallChip
import org.umn.tanipadu.ui.components.SoftButton
import org.umn.tanipadu.ui.components.SummaryRow
import org.umn.tanipadu.ui.components.TaniCard
import org.umn.tanipadu.ui.components.TaniDatePicker
import org.umn.tanipadu.ui.components.TaniTextField
import org.umn.tanipadu.ui.components.bleed
import org.umn.tanipadu.ui.components.showError
import org.umn.tanipadu.ui.screens.seller.StatusPill
import org.umn.tanipadu.ui.theme.LightExtraColors
import org.umn.tanipadu.ui.theme.PillShape
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.angka
import org.umn.tanipadu.ui.theme.Tone
import org.umn.tanipadu.util.bukaWhatsApp
import org.umn.tanipadu.util.panjang
import org.umn.tanipadu.util.pendek
import org.umn.tanipadu.util.rupiah
import org.umn.tanipadu.util.sedang

private fun sapaan(): String = when (LocalTime.now().hour) {
    in 4..10 -> "Selamat Pagi"
    in 11..14 -> "Selamat Siang"
    in 15..17 -> "Selamat Sore"
    else -> "Selamat Malam"
}

@Composable
fun BuyerHomeScreen(
    onSearch: () -> Unit,
    onPrices: () -> Unit,
    onPrice: (String) -> Unit,
    onOffer: (String) -> Unit,
    onSeller: (String) -> Unit,
    onOrders: () -> Unit,
    onAccount: () -> Unit,
    vm: BuyerHomeViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val user = s.user ?: return
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            HeroHeader {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(sapaan(), style = MaterialTheme.typography.headlineSmall, color = TaniTheme.colors.onHero)
                            Text(user.namaTampil, style = MaterialTheme.typography.bodyMedium, color = TaniTheme.colors.onHero.copy(alpha = 0.85f))
                        }
                        Box(Modifier.clip(CircleShape).clickable(onClick = onAccount)) {
                            InitialsAvatar(user.inisialUsaha, 48.dp, Tone(TaniTheme.colors.onHero, TaniTheme.colors.onHero, LightExtraColors.info.main))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier
                            .clip(PillShape)
                            .background(TaniTheme.colors.onHero.copy(alpha = 0.18f))
                            .clickable(onClick = onOrders)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Schedule, null, tint = TaniTheme.colors.onHero, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (s.waiting > 0) "${s.waiting} pengajuan menunggu jawaban" else "Tidak ada pengajuan yang menunggu",
                            style = MaterialTheme.typography.labelMedium,
                            color = TaniTheme.colors.onHero,
                        )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                if (!user.terverifikasi) {
                    Spacer(Modifier.height(16.dp))
                    InfoBanner("Akun sedang diverifikasi admin", TaniTheme.colors.warning, Icons.Outlined.Info)
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(onClick = onSearch)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text("Cari komoditas, Gapoktan, atau lokasi", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                SectionTitle("Adil Price", "Lihat semua", onPrices)
                if (s.loading) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(2) { SkeletonBox(Modifier.weight(1f), 96.dp) } }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        s.prices.forEach { p ->
                            TaniCard(Modifier.weight(1f), onClick = { onPrice(p.commodity.id) }, contentPadding = PaddingValues(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CommodityImage(p.commodity.gambar, 28.dp, shape = CircleShape, source = p.commodity.gambarUrl)
                                    Spacer(Modifier.width(8.dp))
                                    Text(p.commodity.nama, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                AnimatedValueText("${p.hargaHariIni.rupiah()}/${p.commodity.satuan}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
                                PriceWeekTrend(p, Modifier.padding(top = 4.dp))
                                PriceSourceCaption(p, Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
                SectionTitle("Panen segera", "Lihat semua", onSearch)
            }
        }
        item {
            if (s.loading) {
                Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(2) { SkeletonBox(Modifier.width(160.dp), 210.dp) }
                }
            } else if (s.soon.isEmpty()) {
                Text("Belum ada panen dalam waktu dekat.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
            } else {
                LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(s.soon, key = { it.offer.id }) { item ->
                        OfferTile(item, Modifier.width(160.dp)) { onOffer(item.offer.id) }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                SectionTitle("Gapoktan terdekat", "Lihat semua", onSearch)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    s.nearby.forEach { n ->
                        TaniCard(Modifier.weight(1f), onClick = { onSeller(n.profile.id) }, contentPadding = PaddingValues(18.dp)) {
                            InitialsAvatar(n.profile.inisialUsaha, 40.dp)
                            Text(n.profile.namaTampil, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
                            Text("${n.km} km · ${n.count} penjualan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun OfferTile(item: MarketItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val o = item.offer
    val c = item.commodity
    TaniCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(8.dp)) {
        Box {
            CommodityImage(
                o.foto ?: c.gambar,
                modifier = Modifier.fillMaxWidth().height(118.dp),
                shape = MaterialTheme.shapes.small,
                source = o.fotoUri ?: c.gambarUrl.takeIf { o.foto == null },
                contentDescription = o.judul,
            )
            Text(
                if (item.siapKirim) "Siap kirim" else "Panen ${o.tanggalPanen?.pendek()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(6.dp)
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)) {
            Text(o.judul, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(TaniTheme.colors.harvest.main))
                Spacer(Modifier.width(5.dp))
                Text(item.adilPrice?.rupiah() ?: "Belum ada", style = MaterialTheme.typography.titleSmall.angka(), color = MaterialTheme.colorScheme.primary)
                Text("/${c.satuan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    "${item.seller?.desa?.substringAfterLast(", ") ?: "-"} · ${item.km} km",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "Stok ${o.stokTersedia} ${c.satuan}" + (item.perkiraan?.let { " · prediksi ${it.rupiah()}" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = TaniTheme.colors.success.main,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
fun OfferRow(item: MarketItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val o = item.offer
    val c = item.commodity
    TaniCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CommodityImage(
                o.foto ?: c.gambar,
                100.dp,
                shape = MaterialTheme.shapes.small,
                source = o.fotoUri ?: c.gambarUrl.takeIf { o.foto == null },
                contentDescription = o.judul,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(o.judul, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(TaniTheme.colors.harvest.main))
                    Spacer(Modifier.width(5.dp))
                    Text(item.adilPrice?.rupiah() ?: "Belum ada", style = MaterialTheme.typography.titleMedium.angka(), color = MaterialTheme.colorScheme.primary)
                    Text("/${c.satuan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "${item.seller?.desa?.substringAfterLast(", ") ?: "-"} · ${item.km} km",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val ratings by AppGraph.repository.ratings.collectAsStateWithLifecycle()
                    ratings[o.penjualId]?.takeIf { it.jumlah > 0 }?.let { rating ->
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.Star, null, tint = TaniTheme.colors.harvest.main, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(rating.teks(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Pill(if (item.siapKirim) "Siap kirim" else "Panen ${o.tanggalPanen?.pendek()}", if (item.siapKirim) TaniTheme.colors.success else TaniTheme.colors.harvest)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Stok ${o.stokTersedia} ${c.satuan}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(onOffer: (String) -> Unit, vm: MarketViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    MessageEffect(s.refreshError, vm::clearRefreshError)
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Pasar Komoditas")
        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            TaniTextField(
                s.query, vm::onQuery, "Cari komoditas, Gapoktan, desa",
                Modifier.weight(1f), leadingIcon = Icons.Outlined.Search, imeAction = ImeAction.Search,
                trailing = if (s.query.isNotEmpty()) ({ IconButton(onClick = { vm.onQuery("") }) { Icon(Icons.Outlined.Close, "Hapus pencarian") } }) else null,
            )
            Spacer(Modifier.width(10.dp))
            BadgedBox(badge = { if (s.filter.activeCount > 0) Badge { Text(s.filter.activeCount.toString()) } }) {
                IconButton(
                    onClick = vm::openFilter,
                    modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface),
                ) { Icon(Icons.Outlined.FilterList, "Filter") }
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(HarvestKind.entries) { k ->
                FilterChip(
                    selected = s.kind == k,
                    onClick = { vm.onKind(k) },
                    label = { Text(k.label) },
                    shape = PillShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${s.items.size} penjualan", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            s.seller?.let { seller ->
                Pill(seller.namaTampil, TaniTheme.colors.success, Modifier.clip(PillShape).clickable(onClick = vm::clearSeller), Icons.Outlined.Close)
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = vm::cycleSort) {
                Icon(Icons.Outlined.SwapVert, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.sort.label)
            }
        }
        PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = vm::refresh, modifier = Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when {
                    s.loading -> items(4) { SkeletonBox(Modifier.fillMaxWidth(), 124.dp) }
                    s.items.isEmpty() -> item {
                        EmptyState("Tidak ada yang cocok", "Coba kata kunci lain atau atur ulang filter.", Icons.Outlined.SearchOff, "Atur ulang") {
                            vm.onQuery(""); vm.onKind(HarvestKind.SEMUA); vm.resetDraft(); vm.applyFilter(); vm.clearSeller()
                        }
                    }
                    else -> items(s.items, key = { it.offer.id }) { item -> OfferRow(item, Modifier.animateItem()) { onOffer(item.offer.id) } }
                }
            }
        }
    }

    s.draft?.let { draft ->
        ModalBottomSheet(onDismissRequest = vm::dismissFilter, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
                Text("Filter", style = MaterialTheme.typography.titleLarge)
                FieldLabel("Komoditas")
                ChoiceRow(listOf<Pair<String?, String>>(null to "Semua") + vm.commodities.map { it.id to it.namaPendek }, draft.komoditas) { v ->
                    vm.editDraft { it.copy(komoditas = v) }
                }
                FieldLabel("Jarak maksimal")
                ChoiceRow(listOf(null to "Semua", 10 to "≤ 10 km", 20 to "≤ 20 km", 30 to "≤ 30 km"), draft.maxJarak) { v ->
                    vm.editDraft { it.copy(maxJarak = v) }
                }
                FieldLabel("Stok minimal")
                ChoiceRow(listOf(0 to "Semua", 50 to "≥ 50", 100 to "≥ 100", 300 to "≥ 300"), draft.minStok) { v ->
                    vm.editDraft { it.copy(minStok = v ?: 0) }
                }
                Spacer(Modifier.height(20.dp))
                PrimaryButton("Terapkan", vm::applyFilter)
                TextButton(onClick = vm::resetDraft, modifier = Modifier.fillMaxWidth()) {
                    Text("Atur ulang", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (v, label) ->
            FilterChip(
                selected = v == selected,
                onClick = { onSelect(v) },
                label = { Text(label) },
                shape = PillShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

@Composable
fun OfferDetailScreen(
    onBack: () -> Unit,
    onAjukan: (String) -> Unit,
    onOffer: (String) -> Unit,
    onSeller: (String) -> Unit,
    onOrders: () -> Unit,
    vm: OfferDetailViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Detail Penawaran", onBack = onBack)
        val item = s.item
        if (s.loading || item == null) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (!s.loading && item == null) {
                    EmptyState("Penawaran tidak ditemukan", "Mungkin sudah ditutup penjual.", Icons.Outlined.SearchOff)
                } else {
                    SkeletonBox(Modifier.fillMaxWidth(), 200.dp)
                    SkeletonBox(Modifier.fillMaxWidth(0.7f), 24.dp)
                    SkeletonBox(Modifier.fillMaxWidth(0.4f), 24.dp)
                }
            }
            return@Column
        }
        val o = item.offer
        val c = item.commodity
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            CommodityImage(o.foto ?: c.gambar, modifier = Modifier.fillMaxWidth().height(200.dp), shape = MaterialTheme.shapes.large, source = o.fotoUri ?: c.gambarUrl.takeIf { o.foto == null })
            if (o.fotoUri.isNullOrBlank()) Unit
            Text(o.judul, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${item.adilPrice?.rupiah() ?: "—"} / ${c.satuan}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                SmallChip("Harga Adil", TaniTheme.colors.success)
            }
            item.price?.let { PriceSourceCaption(it) }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox(Icons.Outlined.Inventory2, "Stok tersedia", "${o.stokTersedia} ${c.satuan}", Modifier.weight(1f))
                StatBox(Icons.Outlined.CalendarToday, "Perkiraan panen", if (item.siapKirim) "Siap kirim" else o.tanggalPanen?.pendek().orEmpty(), Modifier.weight(1f))
                StatBox(Icons.Outlined.LocationOn, "Jarak", "${item.km} km", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            TaniCard(onClick = { onSeller(o.penjualId) }, contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InitialsAvatar(item.seller?.inisialUsaha.orEmpty(), 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.seller?.namaTampil.orEmpty(), style = MaterialTheme.typography.titleMedium)
                        Text(item.seller?.desa.orEmpty() + ", Kab. Tangerang", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val ratings by AppGraph.repository.ratings.collectAsStateWithLifecycle()
                        RatingBadge(ratings[o.penjualId], Modifier.padding(top = 4.dp))
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            TaniCard(tone = TaniTheme.colors.success, contentPadding = PaddingValues(18.dp)) {
                Text(if (item.siapKirim) "Perkiraan harga minggu depan" else "Perkiraan harga saat panen", style = MaterialTheme.typography.labelMedium, color = TaniTheme.colors.success.onContainer)
                val estimate = if (item.siapKirim) item.price?.forecast(7)?.price else item.perkiraan
                if (estimate != null) {
                    AnimatedValueText("${estimate.rupiah()} / ${c.satuan}", style = MaterialTheme.typography.titleLarge)
                } else {
                    PriceNote(if (item.price?.model == null) "Data belum cukup untuk prediksi" else "Tanggal panen di luar jangkauan prediksi")
                }
            }
            Text("Deskripsi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
            Text(o.deskripsi, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (s.others.isNotEmpty()) {
                Text("Penawaran lain dari Gapoktan ini", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(s.others, key = { it.offer.id }) { other ->
                        OfferTile(other, Modifier.animateItem().width(160.dp)) { onOffer(other.offer.id) }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
            when {
                s.existing != null -> {
                    val e = s.existing!!
                    InfoBanner(
                        "Kamu sudah mengajukan ${e.jumlah} ${c.satuan} (${e.status.label.lowercase()})",
                        TaniTheme.colors.info, Icons.Outlined.Info,
                    )
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton("Lihat di Pesanan Saya", onOrders, icon = Icons.AutoMirrored.Outlined.Assignment)
                }
                !s.available -> {
                    InfoBanner(
                        if (o.status == org.umn.tanipadu.data.OfferStatus.HABIS) "Stok sudah habis"
                        else "Penawaran sudah ditutup penjual",
                        TaniTheme.colors.neutral, Icons.Outlined.Info,
                    )
                }
                !s.verified -> {
                    Text("Menunggu verifikasi admin", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    PrimaryButton("Ajukan Minat", {}, enabled = false)
                }
                else -> PrimaryButton("Ajukan Minat", { onAjukan(o.id) })
            }
        }
    }
}

@Composable
private fun StatBox(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier) {
    TaniCard(modifier, contentPadding = PaddingValues(16.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
fun SubmitInterestScreen(onBack: () -> Unit, onSent: (String) -> Unit, vm: SubmitInterestViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val item = s.item

    LaunchedEffect(s.sentId) { s.sentId?.let { onSent(it); vm.onNavigated() } }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        ScreenHeader("Ajukan Minat", item?.let { "${it.offer.judul} · ${it.seller?.namaTampil}" }, onBack = onBack)
        if (item == null) {
            EmptyState("Penawaran tidak ditemukan", "Mungkin sudah ditutup penjual.", Icons.Outlined.SearchOff)
            return@Column
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            AnimatedVisibility(s.stokBerubah != null) {
                InfoBanner(
                    "${s.stokBerubah}",
                    TaniTheme.colors.danger, Icons.Outlined.ErrorOutline, title = "Stok sudah berubah",
                )
            }
            FieldLabel("Jumlah yang dibutuhkan", required = true)
            QuantityField(
                s.jumlah.value, vm::onJumlah, s.satuan,
                step = if (s.satuan == "butir") 50 else 10,
                error = s.jumlahError, showError = s.jumlah.showError,
                supporting = "Stok tersedia ${s.stok} ${s.satuan}" + (item.offer.tanggalPanen?.let { " · panen ${it.pendek()}" } ?: ""),
                max = s.stok,
            )
            FieldLabel("Harga yang ditawarkan", required = true)
            TaniTextField(
                s.harga.value, vm::onHarga, "0",
                error = s.hargaError, showError = s.harga.showError, onTouched = vm::touchHarga,
                prefix = "Rp ", suffix = "/${s.satuan}", keyboardType = KeyboardType.Number,
                supporting = "Hanya angka, tanpa titik",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                MiniPrice("Adil Price", item.adilPrice?.rupiah() ?: "—", Modifier.weight(1f))
                if (!item.siapKirim) MiniPrice("Perkiraan saat panen", item.perkiraan?.rupiah() ?: "Belum tersedia", Modifier.weight(1f))
            }
            item.price?.let { PriceSourceCaption(it) }
            FieldLabel("Tanggal dibutuhkan", required = true)
            DateField(s.tanggal, { vm.showDatePicker(true) }, error = s.tanggalError, supporting = "Paling cepat ${s.minTanggal.panjang()}")
            FieldLabel("Catatan (opsional)")
            TaniTextField(
                s.catatan.value, vm::onCatatan, "Contoh: untuk pesanan hajatan, mohon dipilih yang segar.",
                error = s.catatanError, singleLine = false, minLines = 2, imeAction = ImeAction.Default,
                supporting = "${s.catatan.value.length}/200",
            )
            Spacer(Modifier.height(12.dp))
            TaniCard {
                SummaryRow("Total barang", s.totalBarang.rupiah())
                SummaryRow("Ongkir (${item.km} km dari GPS)", s.ongkir.rupiah())
                Spacer(Modifier.height(4.dp))
                SummaryRow("Total barang + ongkir", s.total.rupiah(), bold = true)
            }
            Row(Modifier.padding(vertical = 12.dp)) {
                Icon(Icons.Outlined.LocalShipping, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Barang dibayar ke petani, ongkir tunai ke mitra saat tiba.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!s.verified) InfoBanner("Menunggu verifikasi admin", TaniTheme.colors.warning, Icons.Outlined.Info)
            if (!s.available) InfoBanner("Penawaran sudah ditutup", TaniTheme.colors.danger, Icons.Outlined.Info)
        }
        Box(Modifier.navigationBarsPadding().padding(24.dp)) {
            PrimaryButton("Kirim Pengajuan", vm::submit, enabled = s.canSubmit, loading = s.sending)
        }
    }

    if (s.showDatePicker) {
        TaniDatePicker(s.tanggal, s.minTanggal, { vm.showDatePicker(false) }, vm::onTanggal)
    }
}

@Composable
private fun MiniPrice(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.small).background(TaniTheme.colors.success.container).padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TaniTheme.colors.success.onContainer)
        AnimatedValueText(value, style = MaterialTheme.typography.titleMedium, color = TaniTheme.colors.success.onContainer)
    }
}

@Composable
fun InterestSentScreen(interestId: String, onOrders: () -> Unit, onHome: () -> Unit, vm: InterestSentViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val interest = state.interest
    val offer = state.offer
    val c = state.commodity
    val seller = state.seller
    if (interest == null || offer == null || c == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(24.dp)) {
            ScreenHeader("Pengajuan Minat")
            if (state.loading) ListSkeleton(2, 42.dp)
            else EmptyState("Pengajuan tidak tersedia", "", Icons.Outlined.SearchOff, "Lihat Pesanan", onOrders)
        }
        return
    }
    val pending = interestId in LocalPendingOrders.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(104.dp).clip(CircleShape).background(TaniTheme.colors.success.container), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
        }
        Text(if (pending) "Pengajuan tersimpan" else "Pengajuan terkirim", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 24.dp))
        Text(
            if (pending) "Pengajuan akan dikirim saat koneksi tersedia." else
                "${seller?.namaTampil ?: "Penjual"} sudah bisa melihat pengajuanmu.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp, bottom = 20.dp),
        )
        TaniCard {
            SummaryRow("Komoditas", offer.judul)
            SummaryRow("Jumlah", "${interest.jumlah} ${c.satuan}")
            SummaryRow("Harga ditawar", "${interest.hargaTawar.rupiah()}/${c.satuan}")
            SummaryRow("Dibutuhkan", interest.tanggalButuh.sedang())
            SummaryRow("Total + ongkir", interest.total.rupiah())
            SummaryRow("Status", if (pending) "Menunggu sinkron" else interest.status.label, valueColor = TaniTheme.colors.warning.main)
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton("Lihat Pesanan Saya", onOrders)
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Kembali ke Beranda", onHome)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyOrdersScreen(onOffer: (String) -> Unit, onMarket: () -> Unit, onKendala: (String) -> Unit, vm: MyOrdersViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val me = AppGraph.repository.currentUser()

    MessageEffect(s.message, vm::consumeMessage)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Pesanan Saya")
        SegmentedTabs(
            OrderTab.entries.map { it.label },
            OrderTab.entries.indexOf(s.tab),
            { vm.setTab(OrderTab.entries[it]) },
            Modifier.padding(horizontal = 24.dp).padding(top = 4.dp),
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                s.loading -> item { ListSkeleton(3, 60.dp) }
                s.items.isEmpty() -> item {
                    EmptyState("Belum ada pesanan di sini", "", Icons.AutoMirrored.Outlined.Assignment, "Buka Pasar", onMarket)
                }
                else -> items(s.items, key = { it.interest.id }) { item ->
                    OrderCard(
                        item,
                        modifier = Modifier.animateItem(),
                        onOpen = { vm.showDetail(item) },
                        onCancel = { vm.askCancel(item) },
                        onRequest = { vm.askRequest(item) },
                        onKendala = { onKendala(item.interest.id) },
                        onReview = { vm.askReview(item) },
                        onChat = {
                            val seller = item.seller ?: return@OrderCard
                            bukaWhatsApp(
                                context, seller.whatsapp,
                                "Halo ${seller.namaTampil}, saya ${me?.namaTampil}. Pengajuan ${item.offer.judul} ${item.interest.jumlah} ${item.commodity.satuan} " +
                                    "seharga ${item.interest.hargaTawar.rupiah()}/${item.commodity.satuan} sudah diterima di Tani Padu. " + if (item.interest.dibayar) "Terima kasih, pembayaran sudah dikonfirmasi." else "Saya akan transfer ${item.interest.totalBarang.rupiah()}, mohon kirim nomor rekeningnya.",
                            )
                        },
                    )
                }
            }
        }
    }

    s.detail?.let { item -> OrderDetailSheet(item, onDismiss = { vm.showDetail(null) }, onOffer = { vm.showDetail(null); onOffer(item.offer.id) }, onKendala = { vm.showDetail(null); onKendala(item.interest.id) }, onReview = { vm.askReview(item) }) }

    s.reviewing?.let { item ->
        ReviewSheet(item, s, vm)
    }

    s.cancelling?.let { item ->
        ConfirmSheet(
            title = "Batalkan pengajuan?",
            message = "${item.commodity.nama} · ${item.interest.jumlah} ${item.commodity.satuan} ke ${item.seller?.namaTampil}. Penjual belum menjawab, jadi bisa dibatalkan langsung.",
            confirmText = "Ya, Batalkan",
            danger = true,
            loading = s.saving,
            onConfirm = vm::confirmCancel,
            onDismiss = { vm.askCancel(null) },
        )
    }

    s.requesting?.let { item ->
        ConfirmSheet(
            title = "Minta pembatalan?",
            message = "${item.commodity.nama} · ${item.interest.jumlah} ${item.commodity.satuan} sudah diterima ${item.seller?.namaTampil}. Penjual yang memutuskan setuju atau tidak.",
            confirmText = "Kirim Permintaan",
            danger = true,
            confirmEnabled = s.requestReason != null && s.requestNoteError == null,
            loading = s.saving,
            onConfirm = vm::confirmRequest,
            onDismiss = { vm.askRequest(null) },
        ) {
            CancelRequestReason.entries.forEach { r ->
                ReasonOption(r.title, r.subtitle, s.requestReason == r, { vm.onRequestReason(r) })
            }
            if (s.requestReason == CancelRequestReason.LAINNYA) {
                TaniTextField(s.requestNote, vm::onRequestNote, "Tulis alasannya", error = s.requestNoteError, showError = true, singleLine = false, minLines = 2)
            }
            InfoBanner("Hanya bisa sebelum barang dijemput", TaniTheme.colors.danger, Icons.Outlined.Info)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewSheet(item: OrderItem, s: MyOrdersUi, vm: MyOrdersViewModel) {
    ModalBottomSheet(onDismissRequest = { vm.askReview(null) }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp).verticalScroll(rememberScrollState())) {
            Text("Pesanan diterima?", style = MaterialTheme.typography.titleLarge)
            Text(
                "${item.commodity.nama} · ${item.interest.jumlah} ${item.commodity.satuan} dari ${item.seller?.namaTampil.orEmpty()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            FieldLabel("Barang dari penjual", required = true)
            StarPicker(s.bintangPenjual, vm::onBintangPenjual)
            Text(ratingLabel(s.bintangPenjual), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            item.mitra?.let { mitra ->
                FieldLabel("Pengantaran oleh ${mitra.nama}", required = true)
                StarPicker(s.bintangMitra, vm::onBintangMitra)
                Text(ratingLabel(s.bintangMitra), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            FieldLabel("Komentar")
            TaniTextField(
                s.komentar, vm::onKomentar, "Contoh: cabainya segar, sesuai foto",
                error = s.komentarError, showError = true,
                supporting = "${s.komentar.length}/500",
                singleLine = false, minLines = 3, imeAction = ImeAction.Default,
            )
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Kirim Ulasan", vm::confirmReview, enabled = s.bisaKirimUlasan, loading = s.saving, icon = Icons.Filled.Check)
            Text(
                "Ada masalah dengan barang? Tutup ini dan pilih Laporkan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun OrderCard(item: OrderItem, modifier: Modifier = Modifier, onOpen: () -> Unit, onCancel: () -> Unit, onRequest: () -> Unit, onKendala: () -> Unit, onChat: () -> Unit, onReview: () -> Unit) {
    val i = item.interest
    val c = item.commodity
    val dimmed = i.status == OrderStatus.DITOLAK || i.status == OrderStatus.DIBATALKAN
    TaniCard(onClick = onOpen, contentPadding = PaddingValues(18.dp), modifier = modifier.alpha(if (dimmed) 0.7f else 1f)) {
        Row {
            CommodityImage(item.offer.foto ?: c.gambar, 60.dp, source = item.offer.fotoUri ?: c.gambarUrl.takeIf { item.offer.foto == null })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${c.nama} · ${i.jumlah} ${c.satuan}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${i.hargaTawar.rupiah()}/${c.satuan} · ${item.seller?.namaTampil}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(i.total.rupiah(), style = MaterialTheme.typography.titleSmall.angka(), color = MaterialTheme.colorScheme.primary)
                    Text(" · ${i.tanggalButuh.pendek()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            if (i.id in LocalPendingOrders.current) PendingSyncLabel()
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                StatusPill(i.status)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Lihat detail", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        }
        when (i.status) {
            OrderStatus.MENUNGGU -> {
                Spacer(Modifier.height(16.dp))
                OutlinedToneButton("Batalkan Pengajuan", onCancel, TaniTheme.colors.danger, icon = Icons.Outlined.Cancel, height = 48.dp)
            }
            OrderStatus.DITERIMA -> {
                Spacer(Modifier.height(16.dp))
                PaymentInfo(i)
                Spacer(Modifier.height(12.dp))
                val chatAllowed = i.mintaBatal == null || i.dibayar
                val canChat = chatAllowed && !item.seller?.whatsapp.isNullOrBlank()
                val canRequest = i.mintaBatal == null && !i.batalDitolak &&
                    (item.delivery?.status == DeliveryStatus.MENUNGGU_DIJEMPUT || item.delivery == null)
                if (chatAllowed && !canChat) PriceNote("Nomor WhatsApp penjual belum tersedia.")
                if (canChat || canRequest) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (canChat) SoftButton(if (i.dibayar) "Chat Penjual" else "Bayar via WA", onChat, Modifier.weight(1f), icon = Icons.Outlined.ChatBubbleOutline, height = 46.dp)
                        if (canRequest) OutlinedToneButton(if (canChat) "Minta Batal" else "Minta Pembatalan", onRequest, TaniTheme.colors.danger, Modifier.weight(1f), icon = Icons.Outlined.Cancel, height = 46.dp)
                    }
                }
                when {
                    i.mintaBatal != null -> InfoBanner("Minta batal: ${i.mintaBatal}. Menunggu penjual.", TaniTheme.colors.warning, Icons.Outlined.Schedule, Modifier.padding(top = 10.dp))
                    i.batalDitolak -> InfoBanner("Permintaan batal ditolak penjual", TaniTheme.colors.neutral, Icons.Outlined.Info, Modifier.padding(top = 10.dp))
                    else -> Unit
                }
            }
            OrderStatus.DIKIRIM -> if (item.delivery?.menungguAntarUlang == true) {
                InfoBanner(
                    "Gagal antar: ${item.delivery.alasanGagal}. Akan diantar ulang.",
                    TaniTheme.colors.warning, Icons.Outlined.Schedule, Modifier.padding(top = 16.dp),
                )
            } else {
                InfoBanner(
                    item.delivery?.posisiWaktu?.let { "Sedang diantar. Posisi Mitra pukul $it ada di detail." }
                        ?: "Sedang diantar. Siapkan ongkir tunai.",
                    TaniTheme.colors.info, Icons.Outlined.LocalShipping, Modifier.padding(top = 16.dp),
                )
            }
            OrderStatus.SELESAI -> {
                val ulasan = i.ulasan
                if (ulasan == null) {
                    InfoBanner("Barang sudah sampai. Cek dulu, lalu konfirmasi.", TaniTheme.colors.success, Icons.Outlined.Info, Modifier.padding(top = 16.dp))
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Pesanan Diterima", onReview, icon = Icons.Filled.Check, height = 46.dp)
                } else {
                    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ulasanmu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        StarRow(ulasan.bintangPenjual)
                    }
                }
            }
            OrderStatus.DITOLAK, OrderStatus.DIBATALKAN -> {
                if (i.alasan.isNotBlank()) {
                    Text("Alasan: ${i.alasan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                }
                if (i.dibayar) {
                    InfoBanner("Uang ${i.totalBarang.rupiah()} dikembalikan lewat WhatsApp", TaniTheme.colors.info, Icons.Outlined.Info, Modifier.padding(top = 12.dp))
                }
            }
        }
        if (i.status in setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM)) MitraContact(item.delivery, item.mitra)
        KendalaInfo(i)
        if (i.bisaLaporKendala) {
            KendalaLink(onKendala, Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
fun PriceInfoScreen(vm: PriceInfoViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Info Harga")
        HargaStatus(s.loading, s.error, Modifier.padding(horizontal = 24.dp))
        val summary = s.summary
        if (summary == null) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SkeletonBox(Modifier.fillMaxWidth(), 64.dp)
                SkeletonBox(Modifier.fillMaxWidth(), 220.dp)
                ListSkeleton(3, 48.dp)
            }
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            summary.forecast(7)?.let { week -> item {
                TaniCard(tone = TaniTheme.colors.success) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Outlined.TrendingUp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Perkiraan 7 hari", style = MaterialTheme.typography.labelMedium, color = TaniTheme.colors.success.onContainer)
                            Text(
                                "${summary.commodity.nama} · ${week.price.rupiah()}/${summary.commodity.satuan}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            } }
            item {
                LazyRow(Modifier.bleed(24.dp), contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(s.all, key = { it.commodity.id }) { p ->
                        FilterChip(
                            selected = p.commodity.id == s.selected,
                            onClick = { vm.select(p.commodity.id) },
                            label = { Text(p.commodity.nama) },
                            shape = PillShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }
            item {
                val since = summary.terbaru.tanggal.minusDays(if (s.horizon == 7) 13L else 29L)
                val history = summary.riwayat.filter { it.tanggal >= since }
                TaniCard {
                    org.umn.tanipadu.ui.components.AdilLabel()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedValueText("${summary.hargaHariIni.rupiah()}/${summary.commodity.satuan}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        PriceWeekTrend(summary)
                    }
                    PriceSourceCaption(summary, Modifier.padding(top = 4.dp), detail = true)
                    SingleChoiceSegmentedButtonRow(Modifier.padding(vertical = 12.dp)) {
                        listOf(7, 30).forEachIndexed { i, h ->
                            SegmentedButton(
                                selected = s.horizon == h,
                                onClick = { vm.setHorizon(h) },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                                icon = {},
                                label = { Text("$h hari") },
                            )
                        }
                    }
                    PriceChart(history, summary.forecast(s.horizon), height = 180.dp)
                    PriceForecastCaption(summary, s.horizon, Modifier.padding(top = 10.dp))
                }
            }
            item { SectionTitle("Harga komoditas lain") }
            items(s.all, key = { "all-" + it.commodity.id }) { p ->
                TaniCard(modifier = Modifier.animateItem(), onClick = { vm.select(p.commodity.id) }, highlighted = p.commodity.id == s.selected, contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CommodityImage(p.commodity.gambar, 48.dp, source = p.commodity.gambarUrl)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.commodity.nama, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${p.hargaHariIni.rupiah()} /${p.commodity.satuan}", style = MaterialTheme.typography.titleMedium)
                            PriceSourceCaption(p)
                        }
                        PriceWeekTrend(p)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrderDetailSheet(item: OrderItem, onDismiss: () -> Unit, onOffer: () -> Unit, onKendala: () -> Unit, onReview: () -> Unit) {
    val i = item.interest
    val c = item.commodity
    val d = item.delivery
    val steps = listOf(
        "Pengajuan terkirim" to true,
        "Diterima penjual" to (i.status in setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM, OrderStatus.SELESAI)),
        "Pembayaran dikonfirmasi penjual" to i.dibayar,
        "Dijemput Mitra Logistik" to (i.status == OrderStatus.DIKIRIM || i.status == OrderStatus.SELESAI),
        "Sampai di tujuan" to (i.status == OrderStatus.SELESAI),
        "Dikonfirmasi diterima" to (i.ulasan != null),
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CommodityImage(item.offer.foto ?: c.gambar, 52.dp, source = item.offer.fotoUri ?: c.gambarUrl.takeIf { item.offer.foto == null })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${item.offer.judul} · ${i.jumlah} ${c.satuan}", style = MaterialTheme.typography.titleMedium)
                    Text(item.seller?.namaTampil.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(i.status)
            }
            if (i.status != OrderStatus.DITOLAK && i.status != OrderStatus.DIBATALKAN) {
                SectionTitle("Status")
                steps.forEach { (label, done) ->
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (done) Icons.Filled.Check else Icons.Outlined.Schedule, null,
                            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (d != null && d.status == DeliveryStatus.DALAM_PERJALANAN) {
                SectionTitle("Posisi Mitra")
                val mitraLat = d.posisiLat
                val mitraLng = d.posisiLng
                if (mitraLat != null && mitraLng != null) {
                    val me = AppGraph.repository.currentUser()
                    val pins = listOfNotNull(
                        item.offer.lat.takeIf { it != 0.0 }?.let { MapPin("penjual", "Penjual", it, item.offer.lng, TaniTheme.colors.pinPenjual) },
                        me?.let { (it.gpsLat ?: it.lat).takeIf { lat -> lat != 0.0 }?.let { lat -> MapPin("tujuan", "Tujuan", lat, it.gpsLng ?: it.lng, TaniTheme.colors.pinTujuan) } },
                        MapPin("mitra", "Mitra · ${item.mitra?.nama.orEmpty()}", mitraLat, mitraLng, TaniTheme.colors.pinMitra),
                    )
                    TaniMap(200.dp, pins)
                    MapLegend(pins.sortedBy { it.id != "mitra" })
                    Text("Diperbarui pukul ${d.posisiWaktu.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                } else {
                    InfoBanner("Posisi Mitra belum masuk. Muncul begitu HP Mitra membaca GPS.", TaniTheme.colors.neutral, Icons.Outlined.LocalShipping)
                }
            }
            if (i.status == OrderStatus.SELESAI) {
                val ulasan = i.ulasan
                SectionTitle("Ulasan")
                if (ulasan == null) {
                    PrimaryButton("Pesanan Diterima", onReview, icon = Icons.Filled.Check, height = 46.dp)
                } else {
                    TaniCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Penjual", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            StarRow(ulasan.bintangPenjual)
                        }
                        ulasan.bintangMitra?.let {
                            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Pengantaran", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                StarRow(it)
                            }
                        }
                        if (ulasan.komentar.isNotBlank()) {
                            Text("\"${ulasan.komentar}\"", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                        }
                    }
                }
            }
            if (i.status in setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM, OrderStatus.SELESAI)) {
                Spacer(Modifier.height(12.dp))
                PaymentInfo(i)
            }
            KendalaInfo(i)
            if (i.bisaLaporKendala) {
                KendalaLink(onKendala, Modifier.padding(top = 4.dp))
            }
            SectionTitle("Rincian")
            TaniCard {
                SummaryRow("Harga tawar", "${i.hargaTawar.rupiah()}/${c.satuan}")
                SummaryRow("Total barang", i.totalBarang.rupiah())
                SummaryRow("Ongkir (${i.jarakKm} km)", i.ongkir.rupiah())
                SummaryRow("Total", i.total.rupiah(), bold = true)
                SummaryRow("Dibutuhkan", i.tanggalButuh.sedang())
                if (i.catatan.isNotBlank()) SummaryRow("Catatan", i.catatan)
                if (i.alasan.isNotBlank()) SummaryRow("Alasan", i.alasan)
            }
            if (d != null) {
                SectionTitle("Pengiriman")
                TaniCard {
                    SummaryRow("Kode", d.kode)
                    SummaryRow("Mitra Logistik", item.mitra?.nama ?: "Sedang mencari Mitra Logistik")
                    SummaryRow("Rute", "${d.dari} → ${d.ke}")
                    if (d.status == DeliveryStatus.TERKIRIM) {
                        val arrived = listOfNotNull(d.tanggalTerkirim?.sedang(), d.waktuTerkirim.takeIf { it.isNotBlank() }).joinToString(" · ")
                        SummaryRow("Tiba", arrived.ifBlank { "Waktu belum tercatat" })
                    } else {
                        SummaryRow("Jadwal antar", d.jadwalAntar.takeUnless { d.menungguAntarUlang }.orEmpty().ifBlank { "Jam belum ditentukan" })
                    }
                }
            }
            if (i.status in setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM, OrderStatus.SELESAI)) MitraContact(d, item.mitra)
            Spacer(Modifier.height(16.dp))
            SecondaryButton("Lihat penawaran", onOffer)
        }
    }
}
