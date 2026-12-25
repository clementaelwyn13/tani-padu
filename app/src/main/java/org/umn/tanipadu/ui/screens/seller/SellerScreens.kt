package org.umn.tanipadu.ui.screens.seller

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.OfferStatus
import org.umn.tanipadu.data.OrderStatus
import org.umn.tanipadu.data.SampleData
import org.umn.tanipadu.ui.components.LocalPendingOrders
import org.umn.tanipadu.ui.components.PendingSyncLabel
import org.umn.tanipadu.ui.components.AnimatedValueText
import org.umn.tanipadu.ui.components.CommodityImage
import org.umn.tanipadu.ui.components.ConfirmSheet
import org.umn.tanipadu.ui.components.DateField
import org.umn.tanipadu.ui.components.EmptyState
import org.umn.tanipadu.ui.components.FieldLabel
import org.umn.tanipadu.ui.components.HargaStatus
import org.umn.tanipadu.ui.components.HeroHeader
import org.umn.tanipadu.ui.components.IconBadge
import org.umn.tanipadu.ui.components.InfoBanner
import org.umn.tanipadu.ui.components.InitialsAvatar
import org.umn.tanipadu.ui.components.KendalaInfo
import org.umn.tanipadu.ui.components.KendalaLink
import org.umn.tanipadu.ui.components.StarRow
import org.umn.tanipadu.ui.components.bleed
import org.umn.tanipadu.ui.components.ListSkeleton
import org.umn.tanipadu.ui.components.MessageEffect
import org.umn.tanipadu.ui.components.MitraContact
import org.umn.tanipadu.ui.components.OutlinedToneButton
import org.umn.tanipadu.ui.components.Pill
import org.umn.tanipadu.ui.components.PrimaryButton
import org.umn.tanipadu.ui.components.PriceNote
import org.umn.tanipadu.ui.components.PriceSourceCaption
import org.umn.tanipadu.ui.components.AdilLabel
import androidx.compose.foundation.layout.fillMaxHeight
import org.umn.tanipadu.ui.components.PriceWeekTrend
import org.umn.tanipadu.ui.components.QuantityField
import org.umn.tanipadu.ui.components.ReasonOption
import org.umn.tanipadu.ui.components.ScreenHeader
import org.umn.tanipadu.ui.components.SecondaryButton
import org.umn.tanipadu.ui.components.SectionTitle
import org.umn.tanipadu.ui.components.SkeletonBox
import org.umn.tanipadu.ui.components.SoftButton
import org.umn.tanipadu.ui.components.SummaryRow
import org.umn.tanipadu.ui.components.TaniCard
import org.umn.tanipadu.ui.components.TaniDatePicker
import org.umn.tanipadu.ui.components.TaniTextField
import org.umn.tanipadu.ui.components.ToneButton
import org.umn.tanipadu.ui.components.showError
import org.umn.tanipadu.ui.theme.LightExtraColors
import org.umn.tanipadu.ui.theme.PillShape
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.angka
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material3.VerticalDivider
import org.umn.tanipadu.ui.theme.Tone
import org.umn.tanipadu.util.bukaWhatsApp
import org.umn.tanipadu.util.pendek
import org.umn.tanipadu.util.rupiah
import org.umn.tanipadu.util.rupiahSingkat
import org.umn.tanipadu.util.sedang

@Composable
fun SellerHomeScreen(
    onJual: () -> Unit,
    onIncoming: () -> Unit,
    onSales: () -> Unit,
    onPrices: () -> Unit,
    onPrice: (String) -> Unit,
    onAccount: () -> Unit,
    vm: SellerHomeViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val user = s.user ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HeroHeader {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Halo, ${user.nama}", style = MaterialTheme.typography.headlineSmall, color = TaniTheme.colors.onHero)
                        Text(
                            user.namaTampil,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TaniTheme.colors.onHero.copy(alpha = 0.85f),
                        )
                    }
                    Box(Modifier.clip(CircleShape).clickable(onClick = onAccount)) {
                        InitialsAvatar(user.initials, 48.dp, Tone(TaniTheme.colors.onHero, TaniTheme.colors.onHero, LightExtraColors.success.onContainer))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .clip(PillShape)
                        .background(TaniTheme.colors.onHero.copy(alpha = 0.18f))
                        .clickable(enabled = s.nextHarvest == null && user.terverifikasi, onClick = onJual)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Schedule, null, tint = TaniTheme.colors.onHero, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        s.nextHarvest?.let { if (it.tanggalPanen == SampleData.today) "Panen hari ini: ${AppGraph.repository.commodity(it.komoditasId).namaPendek}" else "Panen berikutnya: ${AppGraph.repository.commodity(it.komoditasId).namaPendek} · ${it.tanggalPanen?.pendek()}" }
                            ?: "Belum ada panen · pasang sekarang",
                        style = MaterialTheme.typography.labelMedium,
                        color = TaniTheme.colors.onHero,
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 24.dp)) {
            if (!user.terverifikasi) {
                Spacer(Modifier.height(16.dp))
                InfoBanner("Akun sedang diverifikasi admin", TaniTheme.colors.warning, Icons.Outlined.Info)
            }
            SectionTitle("Adil Price", "Semua harga", onPrices)
            if (s.loading) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(2) { SkeletonBox(Modifier.weight(1f), 120.dp) }
                }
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
            SectionTitle("Bulan ini")
            TaniCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    LedgerCell("Terjual", s.terjual.unitTotals(), Modifier.weight(1f), onSales)
                    VerticalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    LedgerCell("Pendapatan", s.pendapatan.rupiahSingkat(), Modifier.weight(1f), onIncoming, TaniTheme.colors.harvest.onContainer)
                    VerticalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    LedgerCell("Stok aktif", s.stok.unitTotals(), Modifier.weight(1f), onSales)
                }
            }
            Spacer(Modifier.height(12.dp))
            ActionRow(Icons.Outlined.Groups, "Tawaran Masuk", if (s.pending > 0) "${s.pending} perlu dijawab" else "Belum ada yang baru", s.pending, onIncoming)
            SectionTitle("Panen kamu", if (s.panen.isNotEmpty()) "Lihat semua" else null, onSales)
        }
        if (s.panen.isEmpty()) {
            Text(
                "Belum ada panen aktif. Tekan + untuk pasang.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(s.panen, key = { it.id }) { o ->
                    val c = AppGraph.repository.commodity(o.komoditasId)
                    Column(Modifier.width(136.dp).clickable(onClick = onSales)) {
                        CommodityImage(
                            o.foto ?: c.gambar,
                            modifier = Modifier.fillMaxWidth().height(104.dp),
                            shape = MaterialTheme.shapes.medium,
                            source = o.fotoUri ?: c.gambarUrl.takeIf { o.foto == null },
                        )
                        Text(c.namaPendek, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        Text(
                            "${o.stokTersedia} ${c.satuan}" + (o.tanggalPanen?.let { " · ${it.pendek()}" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun Map<String, Int>.unitTotals() =
    toSortedMap().entries.joinToString("\n") { (unit, amount) -> "$amount $unit" }.ifBlank { "0" }

@Composable
private fun LedgerCell(label: String, value: String, modifier: Modifier, onClick: () -> Unit, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AnimatedValueText(value, style = MaterialTheme.typography.titleMedium.angka(), modifier = Modifier.padding(top = 4.dp), color = valueColor)
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, badge: Int, onClick: () -> Unit) {
    TaniCard(onClick = onClick, modifier = Modifier.padding(bottom = 8.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (badge > 0) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error), contentAlignment = Alignment.Center) {
                    Text(badge.toString(), color = MaterialTheme.colorScheme.onError, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.width(8.dp))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SellOfferScreen(
    fotoResult: String?,
    onFotoConsumed: () -> Unit,
    onBack: () -> Unit,
    onOpenCamera: (String) -> Unit,
    onDone: (Boolean) -> Unit,
    vm: SellOfferViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val unit = vm.unit()

    LaunchedEffect(fotoResult) {
        if (fotoResult != null) {
            vm.onFoto(fotoResult)
            onFotoConsumed()
        }
    }
    LaunchedEffect(s.done) { if (s.done) onDone(s.isEdit) }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        ScreenHeader(if (s.isEdit) "Ubah Penjualan" else "Jual Panen", null, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            if (!s.verified) InfoBanner("Akun sedang diverifikasi admin", TaniTheme.colors.warning, Icons.Outlined.Info)
            AnimatedVisibility(s.error != null) {
                InfoBanner(s.error.orEmpty(), TaniTheme.colors.danger, Icons.Outlined.ErrorOutline, Modifier.padding(top = 8.dp))
            }
            StepTitle("1. Hasil panen")
            LazyRow(Modifier.bleed(24.dp), contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(vm.commodities, key = { it.id }) { c ->
                    val sel = c.id == s.komoditasId
                    Column(
                        Modifier
                            .width(80.dp)
                            .alpha(if (s.isEdit && !sel) 0.4f else 1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (sel) TaniTheme.colors.success.container else MaterialTheme.colorScheme.surface)
                            .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                            .clickable(enabled = !s.isEdit) { vm.selectKomoditas(c.id) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CommodityImage(c.gambar, 60.dp, source = c.gambarUrl)
                        Text(
                            c.namaPendek,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sel) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            if (s.isEdit) {
                Text("Jenis komoditas tidak bisa diubah setelah dipasang.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
            StepTitle("2. Perkiraan jumlah")
            QuantityField(
                s.jumlah.value, vm::onJumlah, unit,
                step = if (unit == "butir") 50 else 10,
                error = s.jumlahError, showError = s.jumlah.showError,
                supporting = if (s.isEdit && s.terjual > 0) "Sudah terjual ${s.terjual} $unit, jumlah tidak boleh kurang dari itu" else "Ketik angka atau pakai tombol − / +",
                max = 100_000,
            )
            StepTitle("3. Perkiraan tanggal panen")
            DateField(s.tanggal, { vm.showDatePicker(true) }, error = s.tanggalError)
            StepTitle("4. Foto panen (disarankan)")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    val commodity = AppGraph.repository.commodity(s.komoditasId)
                    CommodityImage(s.foto ?: commodity.gambar, 64.dp, source = s.fotoUri ?: commodity.gambarUrl.takeIf { s.foto == null })
                    if (!s.hasPhoto) {
                        Box(Modifier.size(64.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                            Text("Contoh", style = MaterialTheme.typography.labelSmall, color = TaniTheme.colors.onHero)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                SoftButton(if (!s.hasPhoto) "Ambil Foto" else "Ambil Ulang", { onOpenCamera(s.komoditasId) }, Modifier.weight(1f), Icons.Outlined.CameraAlt, height = 48.dp)
                if (s.hasPhoto) {
                    IconButton(onClick = { vm.onFoto(null) }) { Icon(Icons.Outlined.Delete, "Hapus foto", tint = MaterialTheme.colorScheme.error) }
                }
            }
            Text(
                if (!s.hasPhoto) "Tanpa foto, kartu memakai gambar contoh komoditas." else "Foto terpasang",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
            )
        }
        Box(Modifier.navigationBarsPadding().padding(24.dp)) {
            PrimaryButton(if (s.isEdit) "Simpan Perubahan" else "Kirim Penjualan", vm::submit, enabled = s.canSubmit, loading = s.saving)
        }
    }

    if (s.showDatePicker) {
        TaniDatePicker(s.tanggal, if (s.isEdit) minOf(SampleData.today, s.tanggal) else SampleData.today, { vm.showDatePicker(false) }, vm::onTanggal)
    }
}

@Composable
private fun StepTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 28.dp, bottom = 14.dp))
}

@Composable
fun MySalesScreen(onOffer: (String) -> Unit, onEdit: (String) -> Unit, onJual: () -> Unit, vm: MySalesViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    MessageEffect(s.message, vm::consumeMessage)
    s.deleting?.let { offer ->
        ConfirmSheet(
            title = "Hapus penjualan",
            message = s.deleteReason ?: "Hapus ${offer.judul} dari Penjualan Saya dan Pasar?",
            confirmText = "Hapus Penjualan",
            onConfirm = vm::confirmDelete,
            onDismiss = { vm.askDelete(null) },
            danger = true,
            confirmEnabled = s.deleteReason == null && !s.saving,
        )
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Penjualan Saya")
        if (s.pendingDeletes > 0) {
            Text("${s.pendingDeletes} penghapusan menunggu sinkron", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SalesFilter.entries) { f ->
                FilterChip(
                    selected = s.filter == f,
                    onClick = { vm.setFilter(f) },
                    label = { Text("${f.label} (${s.counts[f] ?: 0})") },
                    shape = PillShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                s.loading -> item { ListSkeleton(3, 76.dp) }
                s.items.isEmpty() -> item {
                    EmptyState("Belum ada penjualan", "", Icons.Outlined.Spa, "Jual Panen", onJual)
                }
                else -> items(s.items, key = { it.offer.id }) { item ->
                    SaleCard(
                        item, modifier = Modifier.animateItem(),
                        onOpen = { onOffer(item.offer.id) },
                        onEdit = { onEdit(item.offer.id) },
                        onToggleClose = { vm.setClosed(item.offer.id, item.offer.status != OfferStatus.DITUTUP) },
                        onDelete = { vm.askDelete(item.offer) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SaleCard(item: SaleItem, modifier: Modifier = Modifier, onOpen: () -> Unit, onEdit: () -> Unit, onToggleClose: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val o = item.offer
    val c = item.commodity
    TaniCard(onClick = onOpen, contentPadding = PaddingValues(16.dp), chevron = true, modifier = modifier.alpha(if (o.status == OfferStatus.DITUTUP) 0.65f else 1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CommodityImage(o.foto ?: c.gambar, 64.dp, source = o.fotoUri ?: c.gambarUrl.takeIf { o.foto == null })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(o.judul, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "Stok ${o.stokTersedia} dari ${o.jumlahAwal} ${c.satuan}" + (o.tanggalPanen?.let { " · Panen ${it.pendek()}" } ?: " · Siap kirim"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                when {
                    o.status == OfferStatus.DITUTUP -> Pill("Ditutup", TaniTheme.colors.neutral)
                    o.status == OfferStatus.HABIS -> Pill("Terjual habis", TaniTheme.colors.neutral)
                    item.menunggu > 0 -> Pill("${item.menunggu} pembeli tertarik", TaniTheme.colors.success)
                    else -> Pill("Menunggu pembeli", TaniTheme.colors.warning)
                }
                if (item.pending) {
                    Text("Menunggu sinkron", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Pilihan lain") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Lihat tawaran") }, onClick = { menu = false; onOpen() })
                    DropdownMenuItem(text = { Text("Ubah penjualan") }, onClick = { menu = false; onEdit() })
                    if (o.status != OfferStatus.HABIS) {
                        DropdownMenuItem(
                            text = { Text(if (o.status == OfferStatus.DITUTUP) "Buka lagi" else "Tutup penawaran") },
                            onClick = { menu = false; onToggleClose() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Hapus penjualan", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
fun IncomingOffersScreen(onBack: (() -> Unit)?, onKendala: (String) -> Unit, vm: IncomingViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val me = AppGraph.repository.currentUser()

    MessageEffect(s.message, vm::consumeMessage)

    val subtitle = when {
        s.diterima > 0 || s.ditolak > 0 || s.selesai > 0 -> listOfNotNull(
            s.diterima.takeIf { it > 0 }?.let { "$it diterima" },
            s.selesai.takeIf { it > 0 }?.let { "$it selesai" },
            s.ditolak.takeIf { it > 0 }?.let { "$it ditolak" },
            s.menunggu.takeIf { it > 0 }?.let { "$it menunggu" },
        ).joinToString(" · ")
        else -> "${s.menunggu} pembeli tertarik"
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Tawaran Masuk", subtitle, onBack = onBack)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            s.focus?.let { f ->
                item {
                    val c = AppGraph.repository.commodity(f.komoditasId)
                    TaniCard(tone = TaniTheme.colors.success, contentPadding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CommodityImage(f.foto ?: c.gambar, 52.dp, source = f.fotoUri ?: c.gambarUrl.takeIf { f.foto == null })
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(f.judul, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Stok tersedia ${f.stokTersedia} ${c.satuan}" + (f.tanggalPanen?.let { " · Panen ${it.pendek()}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TaniTheme.colors.success.onContainer,
                                )
                            }
                        }
                    }
                }
            }
            when {
                s.loading -> item { ListSkeleton(3, 44.dp) }
                s.items.isEmpty() -> item { EmptyState("Belum ada tawaran", "", Icons.Outlined.Groups) }
                else -> items(s.items, key = { it.interest.id }) { item ->
                    InterestCard(
                        item = item,
                        modifier = Modifier.animateItem(),
                        showOfferName = s.focus == null,
                        onAccept = { vm.askAccept(item) },
                        onReject = { vm.askReject(item) },
                        onCancel = { vm.askCancel(item) },
                        onDeclineCancel = { vm.declineCancelRequest(item) },
                        onPayment = { vm.askPayment(item) },
                        onKendala = { onKendala(item.interest.id) },
                        onChat = {
                            val buyer = item.buyer ?: return@InterestCard
                            bukaWhatsApp(
                                context, buyer.whatsapp,
                                "Halo ${buyer.namaTampil}, saya ${me?.nama} dari ${me?.namaTampil}. Tawaran ${item.offer.judul} ${item.interest.jumlah} ${item.commodity.satuan} " +
                                    "seharga ${item.interest.hargaTawar.rupiah()}/${item.commodity.satuan} sudah saya terima di Tani Padu. " +
                                    if (item.interest.dibayar) "Pembayaran sudah saya terima, terima kasih." else "Totalnya ${item.interest.totalBarang.rupiah()}, mohon kabari setelah transfer.",
                            )
                        },
                    )
                }
            }
        }
    }

    s.paying?.let { item ->
        ConfirmSheet(
            title = "Pembayaran Diterima?",
            message = "Pastikan uang ${item.interest.totalBarang.rupiah()} sudah masuk. Setelah ini Mitra Logistik boleh menjemput.",
            confirmText = "Ya, Sudah Diterima",
            confirmEnabled = item.interest.status == OrderStatus.DITERIMA && !item.interest.dibayar && item.interest.mintaBatal == null,
            loading = s.saving,
            onConfirm = vm::confirmPayment,
            onDismiss = { vm.askPayment(null) },
        )
    }

    s.accepting?.let { item ->
        val sisa = item.offer.stokTersedia - item.interest.jumlah
        ConfirmSheet(
            title = "Terima tawaran ${item.buyer?.namaTampil}?",
            message = "Setelah diterima, harga tidak bisa ditawar lagi.",
            confirmText = "Ya, Terima",
            loading = s.saving,
            onConfirm = vm::confirmAccept,
            confirmEnabled = !s.saving,
            onDismiss = { vm.askAccept(null) },
        ) {
            TaniCard {
                SummaryRow("Jumlah", "${item.interest.jumlah} ${item.commodity.satuan}")
                SummaryRow("Harga tawar", "${item.interest.hargaTawar.rupiah()}/${item.commodity.satuan}")
                item.adilPrice?.let { SummaryRow("Adil Price", "${it.rupiah()}/${item.commodity.satuan}") }
                item.price?.let { PriceSourceCaption(it) }
                SummaryRow("Total diterima petani", item.interest.totalBarang.rupiah(), bold = true)
            }
            Spacer(Modifier.height(10.dp))
            InfoBanner(
                "Stok ${item.offer.stokTersedia} → $sisa ${item.commodity.satuan}. Pembayaran lewat WhatsApp.",
                TaniTheme.colors.success,
                Icons.Outlined.LocalShipping,
            )
        }
    }

    s.rejecting?.let { item ->
        ConfirmSheet(
            title = "Tolak tawaran ${item.buyer?.namaTampil}?",
            message = "Stok tidak berubah.",
            confirmText = "Ya, Tolak",
            danger = true,
            loading = s.saving,
            onConfirm = vm::confirmReject,
            onDismiss = { vm.askReject(null) },
        ) {
            FieldLabel("Alasan (opsional)")
            TaniTextField(s.rejectReason, vm::onRejectReason, "Contoh: harga terlalu rendah", singleLine = false, minLines = 2)
        }
    }

    s.cancelling?.let { item ->
        ConfirmSheet(
            title = "Batalkan transaksi?",
            message = "${item.buyer?.namaTampil} · ${item.interest.jumlah} ${item.commodity.satuan} ${item.commodity.namaPendek.lowercase()}. Hanya bisa sebelum barang dijemput.",
            confirmText = "Ya, Batalkan",
            danger = true,
            confirmEnabled = !s.saving && s.cancelReason != null && s.cancelNoteError == null,
            loading = s.saving,
            onConfirm = vm::confirmCancel,
            onDismiss = { vm.askCancel(null) },
        ) {
            CancelReason.entries.forEach { r ->
                ReasonOption(r.title, r.subtitle, s.cancelReason == r, { vm.onCancelReason(r) })
            }
            if (s.cancelReason == CancelReason.LAINNYA) {
                TaniTextField(s.cancelNote, vm::onCancelNote, "Tulis alasannya", error = s.cancelNoteError, showError = true, singleLine = false, minLines = 2)
            }
            InfoBanner(
                if (item.interest.dibayar) "Kembalikan ${item.interest.totalBarang.rupiah()} ke pembeli lewat WhatsApp."
                else "Pembeli dan Mitra ikut diberi tahu.",
                TaniTheme.colors.danger,
                Icons.Outlined.Info,
            )
        }
    }
}

@Composable
private fun InterestCard(
    item: IncomingItem,
    modifier: Modifier = Modifier,
    showOfferName: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onCancel: () -> Unit,
    onDeclineCancel: () -> Unit,
    onPayment: () -> Unit,
    onKendala: () -> Unit,
    onChat: () -> Unit,
) {
    val i = item.interest
    val c = item.commodity
    val dimmed = i.status == OrderStatus.DITOLAK || i.status == OrderStatus.DIBATALKAN
    val cardTone = when {
        i.mintaBatal != null -> TaniTheme.colors.warning
        i.status == OrderStatus.DITERIMA -> TaniTheme.colors.success
        else -> null
    }
    TaniCard(
        modifier = modifier.alpha(if (dimmed) 0.6f else 1f),
        highlighted = cardTone != null,
        tone = cardTone?.copy(main = cardTone.main.copy(alpha = 0.35f), container = MaterialTheme.colorScheme.surface),
    ) {
        if (i.id in LocalPendingOrders.current) PendingSyncLabel()
        Row(verticalAlignment = Alignment.CenterVertically) {
            CommodityImage(item.offer.foto ?: c.gambar, 44.dp, source = item.offer.fotoUri ?: c.gambarUrl.takeIf { item.offer.foto == null })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.buyer?.namaTampil ?: "Pembeli", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    (if (showOfferName) "${c.namaPendek} · " else "") + "${i.jumlah} ${c.satuan} · ${i.tanggalButuh.pendek()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(i.status)
        }
        val difference = item.selisih
        val (gap, gapColor) = when {
            difference == null -> null to MaterialTheme.colorScheme.onSurfaceVariant
            difference < 0 -> "${(-difference).rupiah()} di bawah Adil" to TaniTheme.colors.warning.main
            difference == 0 -> "Sama dengan Adil" to TaniTheme.colors.success.main
            else -> "${difference.rupiah()} di atas Adil" to TaniTheme.colors.success.main
        }
        if (dimmed) {
            Text(
                "Ditawar ${i.hargaTawar.rupiah()}/${c.satuan}" + (item.adilPrice?.let { " · Adil ${it.rupiah()}" } ?: ""),
                style = MaterialTheme.typography.bodySmall.angka(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            OfferPriceStrip(
                "${i.hargaTawar.rupiah()}/${c.satuan}",
                item.adilPrice?.let { "${it.rupiah()}/${c.satuan}" } ?: "Belum ada",
                gap,
                gapColor,
                Modifier.padding(top = 12.dp),
            )
        }
        if (i.catatan.isNotBlank() && !dimmed) {
            Text("“${i.catatan}”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        when (i.status) {
            OrderStatus.MENUNGGU -> {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Terima", onAccept, Modifier.weight(1.2f), enabled = item.stokCukup, icon = Icons.Filled.Check)
                    SecondaryButton("Tolak", onReject, Modifier.weight(1f))
                }
                if (!item.stokCukup) {
                    Text(
                        "Jumlah melebihi stok tersedia (${item.offer.stokTersedia} ${c.satuan}). Tolak atau ubah stok di Penjualan Saya.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            OrderStatus.DITERIMA -> {
                Spacer(Modifier.height(12.dp))
                if (i.dibayar) {
                    InfoBanner("Pembayaran diterima. Mitra jemput saat panen.", TaniTheme.colors.success, Icons.Filled.Check)
                } else if (i.mintaBatal == null) {
                    SoftButton("Tagih via WhatsApp", onChat, icon = Icons.Outlined.ChatBubbleOutline, height = 46.dp)
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton("Pembayaran Diterima", onPayment)
                    Text("Tekan setelah ${i.totalBarang.rupiah()} masuk. Baru setelah itu Mitra menjemput.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(8.dp))
                if (i.mintaBatal != null) {
                    InfoBanner(i.mintaBatal, TaniTheme.colors.warning, Icons.Outlined.ErrorOutline, title = "Pembeli minta pembatalan")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("Tetap Kirim", onDeclineCancel, Modifier.weight(1f))
                        ToneButton("Setujui Batal", onCancel, TaniTheme.colors.danger, Modifier.weight(1f), filled = true, height = 48.dp, enabled = !item.dijemput)
                    }
                } else {
                    if (i.dibayar) {
                        if (item.buyer?.whatsapp.isNullOrBlank()) PriceNote("Nomor WhatsApp pembeli belum tersedia.")
                        else SoftButton("Chat Pembeli", onChat, icon = Icons.Outlined.ChatBubbleOutline, height = 46.dp)
                        Spacer(Modifier.height(10.dp))
                    }
                    if (!item.dijemput) {
                        OutlinedToneButton("Batalkan transaksi", onCancel, TaniTheme.colors.danger)
                    }
                }
            }
            OrderStatus.DIKIRIM -> if (item.gagalAntar != null) {
                InfoBanner("Gagal antar: ${item.gagalAntar}. Dijadwalkan ulang.", TaniTheme.colors.warning, Icons.Outlined.LocalShipping, Modifier.padding(top = 12.dp))
            } else {
                Unit
            }
            OrderStatus.SELESAI -> {
                val ulasan = i.ulasan
                if (ulasan == null) {
                    Text("Belum ada ulasan dari pembeli.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                } else {
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ulasan pembeli", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        StarRow(ulasan.bintangPenjual)
                    }
                    if (ulasan.komentar.isNotBlank()) {
                        Text("\"${ulasan.komentar}\"", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            OrderStatus.DITOLAK, OrderStatus.DIBATALKAN -> {
                if (i.alasan.isNotBlank()) {
                    Text("Alasan: ${i.alasan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (i.dibayar) {
                    InfoBanner("Kembalikan ${i.totalBarang.rupiah()} ke pembeli lewat WhatsApp", TaniTheme.colors.info, Icons.Outlined.Info, Modifier.padding(top = 10.dp))
                }
            }
        }
        if (i.status in setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM)) MitraContact(item.delivery, item.mitra)
        KendalaInfo(i)
        if (i.bisaLaporKendala) {
            KendalaLink(onKendala, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun StatusPill(status: OrderStatus) {
    val tone = when (status) {
        OrderStatus.MENUNGGU -> TaniTheme.colors.warning
        OrderStatus.DITERIMA -> TaniTheme.colors.success
        OrderStatus.DIKIRIM -> TaniTheme.colors.info
        OrderStatus.SELESAI -> TaniTheme.colors.success
        OrderStatus.DITOLAK, OrderStatus.DIBATALKAN -> TaniTheme.colors.danger
    }
    Pill(status.label, tone, icon = if (status == OrderStatus.DITERIMA || status == OrderStatus.SELESAI) Icons.Filled.Check else null)
}

@Composable
private fun OfferPriceStrip(offered: String, adil: String, gap: String?, gapColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ditawar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AnimatedValueText(offered, style = MaterialTheme.typography.titleMedium.angka())
            }
            Box(Modifier.width(1.dp).height(28.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                AdilLabel()
                AnimatedValueText(adil, style = MaterialTheme.typography.titleMedium.angka(), color = TaniTheme.colors.harvest.onContainer)
            }
        }
        if (gap != null) {
            Text(gap, style = MaterialTheme.typography.labelMedium, color = gapColor, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
fun CheckPriceScreen(onPrice: (String) -> Unit, vm: PriceListViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Cek Harga")
        LazyColumn(
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { HargaStatus(s.loading, s.error) }
            if (s.prices.isEmpty()) {
                item { ListSkeleton(5, 52.dp) }
            } else {
                val highlight = s.prices.mapNotNull { price -> price.forecast(7)?.let { price to it } }
                    .maxByOrNull { (price, forecast) -> kotlin.math.abs(forecast.price - price.hargaHariIni) * 100.0 / price.hargaHariIni }
                highlight?.let { (h, forecast) ->
                    item {
                        TaniCard(tone = TaniTheme.colors.success, onClick = { onPrice(h.commodity.id) }, chevron = true) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Outlined.TrendingUp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Perkiraan 7 hari", style = MaterialTheme.typography.labelMedium, color = TaniTheme.colors.success.onContainer)
                                    Text(
                                        "${h.commodity.nama} · ${forecast.price.rupiah()}/${h.commodity.satuan}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                        }
                    }
                }
                if (highlight == null) item { PriceNote("Data belum cukup untuk prediksi") }
                items(s.prices, key = { it.commodity.id }) { p ->
                    TaniCard(modifier = Modifier.animateItem(), onClick = { onPrice(p.commodity.id) }, contentPadding = PaddingValues(16.dp), chevron = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CommodityImage(p.commodity.gambar, 52.dp, source = p.commodity.gambarUrl)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.commodity.nama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    AnimatedValueText(p.hargaHariIni.rupiah(), style = MaterialTheme.typography.titleLarge.angka())
                                    Text(" /${p.commodity.satuan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                                }
                                PriceSourceCaption(p)
                            }
                            Spacer(Modifier.width(4.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                PriceWeekTrend(p)
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
