package org.umn.tanipadu.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.umn.tanipadu.data.*
import org.umn.tanipadu.ui.components.*
import org.umn.tanipadu.ui.components.HargaStatus
import org.umn.tanipadu.ui.screens.auth.roleTone
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.angka
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material3.VerticalDivider
import org.umn.tanipadu.ui.theme.Tone
import org.umn.tanipadu.util.persenBertanda
import org.umn.tanipadu.util.rupiah
import org.umn.tanipadu.util.sedang

enum class UserFilter(val label: String) { SEMUA("Semua"), MENUNGGU("Verifikasi"), DIBLOKIR("Diblokir") }
enum class AdminRoleFilter(val label: String, val role: Role?) { SEMUA("Semua", null), PETANI("Petani", Role.PENJUAL), PEMBELI("Pembeli", Role.PEMBELI), LOGISTIK("Logistik", Role.LOGISTIK) }
enum class AdminPeriod(val label: String, val days: Long) { HARI_INI("Hari Ini", 1), TUJUH_HARI("7 Hari", 7), BULAN_INI("Bulan Ini", 31) }
enum class ActivityFilter(val label: String, val type: ActivityType?) {
    SEMUA("Semua", null), TRANSAKSI("Transaksi", ActivityType.TRANSAKSI), PENGIRIMAN("Pengiriman", ActivityType.PENGIRIMAN), AKUN("Pendaftaran", ActivityType.AKUN), PEMBATALAN("Pembatalan", ActivityType.PEMBATALAN), KENDALA("Kendala", ActivityType.KENDALA),
}

data class AdminKendalaItem(
    val interest: Interest,
    val offer: Offer,
    val seller: Profile?,
    val buyer: Profile?,
    val delivery: Delivery?,
) {
    val reporter: Profile? get() = if (interest.kendala?.pelapor == Role.PENJUAL) seller else buyer
}

data class AdminUi(
    val loading: Boolean = true,
    val user: Profile? = null,
    val users: List<Profile> = emptyList(),
    val activities: List<ActivityLog> = emptyList(),
    val prices: List<PriceSummary> = emptyList(),
    val priceLoading: Boolean = false,
    val priceError: String? = null,
    val userFilter: UserFilter = UserFilter.MENUNGGU,
    val userQuery: String = "",
    val roleFilter: AdminRoleFilter = AdminRoleFilter.SEMUA,
    val activityFilter: ActivityFilter = ActivityFilter.SEMUA,
    val activityQuery: String = "",
    val period: AdminPeriod = AdminPeriod.HARI_INI,
    val reviewId: String? = null,
    val saving: Boolean = false,
    val documentUri: Uri? = null,
    val blockId: String? = null,
    val message: String? = null,
    val documentUserId: String? = null,
    val kendalas: List<AdminKendalaItem> = emptyList(),
    val kendalaId: String? = null,
    val cancelKendalaDecision: Boolean? = null,
) {
    val openKendalas get() = kendalas.filter { it.interest.kendalaTerbuka }
    val selectedKendala get() = kendalas.firstOrNull { it.interest.id == kendalaId }
    val shownKendalas get() = kendalas.filter {
        val k = it.interest.kendala
        activityQuery.isBlank() || "${it.offer.judul} ${it.seller?.namaTampil} ${it.buyer?.namaTampil} ${it.delivery?.kode} ${k?.alasan} ${k?.catatan} ${k?.keputusan}".contains(activityQuery.trim(), true)
    }.sortedBy { !it.interest.kendalaTerbuka }
    val pending get() = users.filter { it.verifikasi == VerificationStatus.MENUNGGU && !it.diblokir }
    val shownUsers get() = users.filter {
        when (userFilter) {
            UserFilter.MENUNGGU -> it.verifikasi == VerificationStatus.MENUNGGU && !it.diblokir
            UserFilter.SEMUA -> true
            UserFilter.DIBLOKIR -> it.diblokir
        }
    }.filter { roleFilter.role == null || it.peran == roleFilter.role }
        .filter { userQuery.isBlank() || listOf(it.namaTampil, it.nama, it.whatsapp, it.desa).any { text -> text.contains(userQuery.trim(), true) } }
    val shownActivities get() = activities.filter { activityFilter.type == null || it.jenis == activityFilter.type }
        .filter { activityQuery.isBlank() || "${it.judul} ${it.detail} ${it.tanggal.sedang()}".contains(activityQuery.trim(), true) }
    val periodActivities get() = activities.filter {
        val start = if (period == AdminPeriod.BULAN_INI) SampleData.today.withDayOfMonth(1) else SampleData.today.minusDays(period.days - 1)
        !it.tanggal.isBefore(start) && !it.tanggal.isAfter(SampleData.today)
    }
}

class AdminViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val ui = MutableStateFlow(AdminUi())
    private val kendalas = combine(repo.interests, repo.offers, repo.deliveries, repo.profiles) { interests, offers, deliveries, profiles ->
        interests.filter { it.kendala != null }.mapNotNull { i ->
            val o = offers.firstOrNull { it.id == i.offerId } ?: repo.orderOffer(i.offerId) ?: return@mapNotNull null
            AdminKendalaItem(i, o, profiles.firstOrNull { it.id == o.penjualId }, profiles.firstOrNull { it.id == i.pembeliId }, deliveries.firstOrNull { it.interestId == i.id })
        }
    }
    private val priceUi = combine(ui, repo.hargaState) { u, feed ->
        u.copy(prices = feed.summaries, priceLoading = feed.loading, priceError = feed.error)
    }
    val state: StateFlow<AdminUi> = combine(priceUi, repo.currentUserId, repo.profiles, repo.activities, kendalas) { u, id, profiles, activities, cases ->
        u.copy(user = profiles.firstOrNull { it.id == id }, users = profiles.filter { it.peran != Role.ADMIN && it.peran != null }, activities = activities, kendalas = cases)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> ui.update { it.copy(loading = value) } } }
    }

    fun openKendala(id: String) = ui.update { it.copy(kendalaId = id, cancelKendalaDecision = null) }
    fun closeKendala() = ui.update { it.copy(kendalaId = null, cancelKendalaDecision = null) }
    fun askKendalaDecision(cancel: Boolean?) = ui.update { it.copy(cancelKendalaDecision = cancel) }
    fun resolveKendala() {
        val u = ui.value
        val id = u.kendalaId ?: return
        val cancel = u.cancelKendalaDecision ?: return
        process({ repo.resolveKendala(id, cancel) }) { state, result ->
            state.copy(kendalaId = null, cancelKendalaDecision = null,
                message = (result as? ActionResult.Error)?.message ?: if (cancel) "Transaksi dibatalkan." else "Kendala ditutup.")
        }
    }

    fun setUserFilter(value: UserFilter) = ui.update { it.copy(userFilter = value) }
    fun setUserQuery(value: String) = ui.update { it.copy(userQuery = value) }
    fun setRoleFilter(value: AdminRoleFilter) = ui.update { it.copy(roleFilter = value) }
    fun setActivityFilter(value: ActivityFilter) = ui.update { it.copy(activityFilter = value) }
    fun setActivityQuery(value: String) = ui.update { it.copy(activityQuery = value) }
    fun setPeriod(value: AdminPeriod) = ui.update { it.copy(period = value) }
    fun openDocuments(id: String) = ui.update { it.copy(documentUserId = id) }
    fun closeDocuments() = ui.update { it.copy(documentUserId = null) }
    fun askReject(id: String) = ui.update { it.copy(reviewId = id, documentUserId = null) }
    fun dismissReview() = ui.update { it.copy(reviewId = null, blockId = null) }
    fun askBlock(id: String) = ui.update { it.copy(blockId = id) }
    fun approve(id: String) = review(id, true)
    fun reject() = ui.value.reviewId?.let { review(it, false) }
    fun clearMessage() = ui.update { it.copy(message = null) }
    private fun review(id: String, approve: Boolean) {
        process({ repo.reviewAdminUser(id, approve) }) { state, result ->
            state.copy(reviewId = null, documentUserId = null,
                message = (result as? ActionResult.Error)?.message ?: if (approve) "Akun disetujui" else "Dokumen ditolak.")
        }
    }

    fun block(id: String, blocked: Boolean) {
        process({ repo.setAdminUserBlocked(id, blocked) }) { state, result ->
            state.copy(blockId = null, message = (result as? ActionResult.Error)?.message ?: if (blocked) "Akun diblokir" else "Blokir akun dibuka")
        }
    }

    fun openDocument(document: String) {
        if (ui.value.saving) return
        ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                val uri = repo.documentUri(document)
                ui.update { it.copy(documentUri = uri, message = if (uri == null) "Berkas sudah tidak tersedia." else null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ui.update { it.copy(message = "Dokumen belum bisa dibuka. Periksa koneksi dan coba lagi.") }
            } finally {
                ui.update { it.copy(saving = false) }
            }
        }
    }

    fun documentOpened() = ui.update { it.copy(documentUri = null) }

    private fun process(action: suspend () -> ActionResult, finish: (AdminUi, ActionResult) -> AdminUi) {
        if (ui.value.saving) return
        ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = action()
            ui.update { finish(it, result).copy(saving = false) }
        }
    }
}

@Composable
fun AdminHomeScreen(onUsers: () -> Unit, onActivity: () -> Unit, onKendala: () -> Unit, onPrices: () -> Unit, onAccount: () -> Unit, onDeliveries: () -> Unit = {}, vm: AdminViewModel = viewModel()) {
    val deliveries by AppGraph.repository.deliveries.collectAsStateWithLifecycle()
    val s by vm.state.collectAsStateWithLifecycle()
    val user = s.user ?: return
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            HeroHeader {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Halo, ${user.nama}", style = MaterialTheme.typography.headlineSmall, color = TaniTheme.colors.onHero)
                        }
                        Box(Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onAccount).semantics { contentDescription = "Buka akun Admin" }) {
                            InitialsAvatar(user.initials, 48.dp, TaniTheme.colors.success.copy(container = MaterialTheme.colorScheme.surface))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.clip(MaterialTheme.shapes.extraLarge).background(TaniTheme.colors.onHero.copy(alpha = 0.18f)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LocationOn, null, tint = TaniTheme.colors.onHero, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wilayah pantauan: ${user.wilayah}", style = MaterialTheme.typography.labelMedium, color = TaniTheme.colors.onHero)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(16.dp))
                TaniCard(tone = TaniTheme.colors.admin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            s.pending.take(3).forEach { InitialsAvatar(it.initials, 30.dp, roleTone(it.peran)) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${s.pending.size} akun baru", style = MaterialTheme.typography.titleSmall)
                                Text("Menunggu verifikasi", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        ToneButton("Tinjau", onUsers, TaniTheme.colors.admin, Modifier.width(96.dp), height = 44.dp, filled = true)
                    }
                }
                Spacer(Modifier.height(12.dp))
                val kendalaTone = if (s.openKendalas.isEmpty()) TaniTheme.colors.success else TaniTheme.colors.warning
                TaniCard(tone = kendalaTone, onClick = onKendala) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(if (s.openKendalas.isEmpty()) Icons.Outlined.TaskAlt else Icons.Outlined.ReportProblem, kendalaTone, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (s.openKendalas.isEmpty()) "Tidak ada kendala terbuka" else "${s.openKendalas.size} kendala perlu ditangani", style = MaterialTheme.typography.titleSmall)
                        }
                        if (s.openKendalas.isNotEmpty()) ToneButton("Tangani", onKendala, kendalaTone, Modifier.width(104.dp), height = 44.dp, filled = true)
                    }
                }
                Spacer(Modifier.height(12.dp))
                val running = deliveries.count { it.status == DeliveryStatus.DALAM_PERJALANAN }
                val waiting = deliveries.count { it.status == DeliveryStatus.MENUNGGU_DIJEMPUT }
                TaniCard(tone = TaniTheme.colors.info, onClick = onDeliveries, chevron = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.LocalShipping, TaniTheme.colors.info, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("$running sedang diantar", style = MaterialTheme.typography.titleSmall)
                            Text("$waiting menunggu dijemput", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                SectionTitle("Peringatan harga", "Lihat semua", onPrices)
                val alerts = priceAlerts(s.prices).take(2)
                if (s.loading) {
                    ListSkeleton(1, 40.dp)
                } else if (alerts.isEmpty()) {
                    PriceNote("Belum ada peringatan")
                } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    alerts.forEach { (price, change) ->
                        PriceAlertCard(price, change, Modifier.weight(1f))
                    }
                }
                SectionTitle("Ringkasan Aktivitas")
                SegmentedTabs(AdminPeriod.entries.map { it.label }, AdminPeriod.entries.indexOf(s.period), { vm.setPeriod(AdminPeriod.entries[it]) })
                Spacer(Modifier.height(12.dp))
                TaniCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        AdminStat("${s.periodActivities.count { it.jenis == ActivityType.AKUN }}", "Akun", Modifier.weight(1f))
                        VerticalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        AdminStat("${s.periodActivities.count { it.jenis == ActivityType.TRANSAKSI }}", "Transaksi", Modifier.weight(1f))
                        VerticalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        AdminStat("${s.periodActivities.count { it.jenis == ActivityType.PENGIRIMAN }}", "Pengiriman", Modifier.weight(1f))
                    }
                }
                SectionTitle("Aktivitas Terbaru", "Lihat semua", onActivity)
            }
        }
        items(s.activities.take(3), key = { it.id }) { a -> Box(Modifier.padding(horizontal = 24.dp, vertical = 5.dp)) { ActivityRow(a) } }
    }
}

@Composable
private fun PriceAlertCard(price: PriceSummary, change: Double, modifier: Modifier) {
    val c = price.commodity
    val tone = if (change > 0) TaniTheme.colors.danger else TaniTheme.colors.warning
    TaniCard(modifier, tone = tone, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CommodityImage(c.gambar, 28.dp, source = c.gambarUrl)
            Spacer(Modifier.width(6.dp))
            Text(c.nama, style = MaterialTheme.typography.labelMedium)
        }
        Text(change.persenBertanda(), style = MaterialTheme.typography.titleLarge.angka(), color = tone.onContainer, modifier = Modifier.padding(top = 8.dp))
        Text("dalam 7 hari", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun priceAlerts(prices: List<PriceSummary>): List<Pair<PriceSummary, Double>> =
    prices.mapNotNull { price ->
        price.perubahanPersen?.takeIf {
            price.terbaru.sumber != PriceSource.DATA_AWAL && kotlin.math.abs(it) >= 3
        }?.let { price to it }
    }.sortedByDescending { kotlin.math.abs(it.second) }

@Composable
private fun AdminStat(value: String, label: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.angka(), modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun ActivityRow(a: ActivityLog) {
    val (icon, tone) = when (a.jenis) {
        ActivityType.AKUN -> Icons.Outlined.PersonAdd to TaniTheme.colors.info
        ActivityType.TRANSAKSI -> Icons.Outlined.SwapHoriz to TaniTheme.colors.success
        ActivityType.PENGIRIMAN -> Icons.Outlined.LocalShipping to TaniTheme.colors.warning
        ActivityType.PEMBATALAN -> Icons.Outlined.Cancel to TaniTheme.colors.danger
        ActivityType.KENDALA -> Icons.Outlined.Warning to TaniTheme.colors.warning
    }
    TaniCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tone, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.judul, style = MaterialTheme.typography.titleSmall)
                Text(a.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun AdminPricesScreen(onPrice: (String) -> Unit, vm: AdminViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val order = listOf("beras", "cabai", "bawang", "telur", "tomat", "jagung")
    val prices = s.prices.sortedBy { order.indexOf(it.commodity.id) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Monitor Harga")
        HargaStatus(s.priceLoading, s.priceError, Modifier.padding(horizontal = 24.dp))
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (s.loading) item { ListSkeleton(4, 40.dp) }
            else {
                items(prices.chunked(2)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { p ->
                            TaniCard(Modifier.weight(1f), onClick = { onPrice(p.commodity.id) }, contentPadding = PaddingValues(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CommodityImage(p.commodity.gambar, 28.dp, source = p.commodity.gambarUrl)
                                    Spacer(Modifier.width(8.dp))
                                    Text(p.commodity.nama, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                }
                                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Bottom) {
                                    Text(p.hargaHariIni.rupiah(), style = MaterialTheme.typography.titleMedium)
                                    Text("/${p.commodity.satuan}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                PriceWeekTrend(p)
                                PriceSourceCaption(p)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item { SectionTitle("Peringatan harga") }
                val alerts = priceAlerts(s.prices)
                if (alerts.isEmpty()) item {
                    PriceNote("Belum ada perubahan di atas 3% minggu ini")
                }
                items(alerts, key = { it.first.commodity.id }) { (p, change) ->
                    val alertTone = if (change > 0) TaniTheme.colors.danger else TaniTheme.colors.warning
                    TaniCard(onClick = { onPrice(p.commodity.id) }, chevron = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CommodityImage(p.commodity.gambar, 40.dp, shape = androidx.compose.foundation.shape.CircleShape, source = p.commodity.gambarUrl)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.commodity.nama, style = MaterialTheme.typography.titleSmall)
                                Text("Perubahan 7 hari", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(change.persenBertanda(), style = MaterialTheme.typography.titleSmall.angka(), color = alertTone.main)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun adminChipColors() = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(vm: AdminViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbar.current
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(s.documentUri) {
        val uri = s.documentUri ?: return@LaunchedEffect
        try {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (uri.scheme == "content") intent.setDataAndType(uri, context.contentResolver.getType(uri))
            context.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            snackbar.showSnackbar("Belum ada aplikasi untuk membuka dokumen ini.")
        } finally {
            vm.documentOpened()
        }
    }
    androidx.compose.runtime.LaunchedEffect(s.message) {
        s.message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Pengguna", "${s.users.size} akun · ${s.pending.size} menunggu verifikasi")
        Box(Modifier.padding(horizontal = 24.dp)) { TaniTextField(s.userQuery, vm::setUserQuery, "Cari nama atau nomor HP", leadingIcon = Icons.Outlined.Search, imeAction = ImeAction.Search) }
        PrimaryTabRow(selectedTabIndex = UserFilter.entries.indexOf(s.userFilter), containerColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(horizontal = 24.dp)) {
            UserFilter.entries.forEach { filter -> Tab(s.userFilter == filter, { vm.setUserFilter(filter) }, text = { Text(filter.label, style = MaterialTheme.typography.labelLarge) }) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AdminRoleFilter.entries) { filter -> FilterChip(s.roleFilter == filter, { vm.setRoleFilter(filter) }, { Text(filter.label) }, shape = MaterialTheme.shapes.extraLarge, colors = adminChipColors()) }
        }
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when {
                s.loading -> item { ListSkeleton(3, 44.dp) }
                s.shownUsers.isEmpty() -> item { EmptyState("Tidak ada akun", "Coba ubah pencarian atau filter peran.", Icons.Outlined.VerifiedUser) }
                else -> items(s.shownUsers, key = { it.id }) { p ->
                    val tone = roleTone(p.peran)
                    TaniCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InitialsAvatar(p.initials, 44.dp, tone)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (p.peran == Role.PEMBELI) p.namaTampil else p.nama, style = MaterialTheme.typography.titleSmall)
                                Text("${if (p.peran == Role.PENJUAL) "Petani" else p.peran?.label} · ${p.desa.substringAfterLast(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Pill(if (p.diblokir) "Diblokir" else if (p.verifikasi == VerificationStatus.MENUNGGU) "Menunggu" else p.verifikasi.label, if (p.diblokir || p.verifikasi == VerificationStatus.DITOLAK) TaniTheme.colors.danger else tone)
                        }
                        val documents = p.verificationFiles
                        if (documents.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                documents.forEach { document ->
                                    AssistChip(onClick = { vm.openDocument(document) }, enabled = !s.saving, label = { Text(documentName(document)) }, leadingIcon = { Icon(Icons.Outlined.Description, null, Modifier.size(18.dp)) })
                                }
                            }
                        }
                        if (p.verifikasi == VerificationStatus.MENUNGGU && !p.diblokir) {
                            Spacer(Modifier.height(16.dp))
                            SoftButton("Tinjau dokumen", { vm.openDocuments(p.id) }, icon = Icons.Outlined.Description)
                        } else {
                            TextButton({ if (p.diblokir) vm.block(p.id, false) else vm.askBlock(p.id) }) { Text(if (p.diblokir) "Buka blokir" else "Blokir akun", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
    val documentUser = s.users.firstOrNull { it.id == s.documentUserId }
    if (documentUser != null) {
        ModalBottomSheet(onDismissRequest = vm::closeDocuments, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Dokumen ${documentUser.nama}", style = MaterialTheme.typography.titleLarge)
                val documents = documentUser.verificationFiles
                documents.forEach { document -> DocumentPreviewCard(document, s.saving) { vm.openDocument(document) } }
                if (documents.isEmpty()) EmptyState("Dokumen belum tersedia", "Mungkin masih menunggu sinkron.")
                if (documentUser.verifikasi == VerificationStatus.MENUNGGU && !documentUser.diblokir) {
                    PrimaryButton("Setujui", { vm.approve(documentUser.id) }, enabled = documents.isNotEmpty(), loading = s.saving, icon = Icons.Filled.Check)
                    ToneButton("Tolak", { vm.askReject(documentUser.id) }, TaniTheme.colors.danger, height = 48.dp)
                }
                SecondaryButton("Tutup", vm::closeDocuments)
            }
        }
    }
    val review = s.users.firstOrNull { it.id == s.reviewId }
    if (review != null) ConfirmSheet("Tolak verifikasi akun?", "Dokumen ${review.namaTampil} akan ditolak. Pengguna perlu melengkapi ulang profil sebelum bisa memakai fitur transaksi.", "Ya, Tolak", { vm.reject() }, vm::dismissReview, danger = true, loading = s.saving)
    val block = s.users.firstOrNull { it.id == s.blockId }
    if (block != null) ConfirmSheet("Blokir akun?", "${block.namaTampil} akan ditandai Diblokir di daftar pengguna. Blokir dapat dibuka kembali dari tab Diblokir.", "Blokir", { vm.block(block.id, true) }, vm::dismissReview, danger = true, loading = s.saving)
}

@Composable
private fun DocumentPreviewCard(document: String, saving: Boolean, onOpen: () -> Unit) {
    TaniCard(contentPadding = PaddingValues(16.dp)) {
        Text(documentName(document), style = MaterialTheme.typography.titleMedium)
        PrimaryButton("Buka dokumen", onOpen, enabled = !saving)
    }
}

@Composable
fun AdminActivityScreen(onBack: (() -> Unit)? = null, initialKendala: Boolean = false, vm: AdminViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(initialKendala) { if (initialKendala) vm.setActivityFilter(ActivityFilter.KENDALA) }
    MessageEffect(s.message, vm::clearMessage)
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(if (initialKendala) "Kendala Pesanan" else "Aktivitas", null, onBack = onBack)
        Box(Modifier.padding(horizontal = 24.dp)) { TaniTextField(s.activityQuery, vm::setActivityQuery, "Cari aktivitas", leadingIcon = Icons.Outlined.Search, imeAction = ImeAction.Search) }
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ActivityFilter.entries) { filter -> FilterChip(s.activityFilter == filter, { vm.setActivityFilter(filter) }, { Text(filter.label) }, shape = MaterialTheme.shapes.extraLarge, colors = adminChipColors()) }
        }
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!s.loading && s.activityFilter in setOf(ActivityFilter.SEMUA, ActivityFilter.KENDALA)) {
                item { SectionTitle("Kendala pesanan (${s.openKendalas.size} terbuka)") }
                if (s.shownKendalas.isEmpty()) item { EmptyState("Tidak ada kendala", "") }
                items(s.shownKendalas, key = { "kendala-${it.interest.id}" }) { item ->
                    val open = item.interest.kendalaTerbuka
                    val kendalaTone = if (open) TaniTheme.colors.warning else TaniTheme.colors.neutral
                    TaniCard(onClick = { vm.openKendala(item.interest.id) }, tone = kendalaTone, chevron = !open) {
                        Text("${item.delivery?.kode ?: item.interest.id} · ${item.offer.judul}", style = MaterialTheme.typography.titleSmall)
                        Text("${item.reporter?.namaTampil} · ${item.interest.kendala?.alasan}", style = MaterialTheme.typography.bodySmall)
                        if (open) {
                            Spacer(Modifier.height(14.dp))
                            ToneButton("Tinjau dan putuskan", { vm.openKendala(item.interest.id) }, kendalaTone, height = 44.dp, filled = true)
                        } else Text("Diputuskan: ${item.interest.kendala?.keputusan}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                item { SectionTitle("Catatan aktivitas") }
            }
            if (s.loading) item { ListSkeleton(3, 40.dp) }
            else if (s.shownActivities.isEmpty()) item { EmptyState("Tidak ada aktivitas", "Coba kata kunci atau jenis aktivitas lain.") }
            else s.shownActivities.groupBy { it.tanggal }.forEach { (day, list) ->
                item(key = "h-$day") { Text(day.sedang(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                items(list, key = { it.id }) { ActivityRow(it) }
            }
        }
    }
    s.selectedKendala?.let { item ->
        AdminKendalaSheet(item, s.cancelKendalaDecision, s.saving, vm::closeKendala, vm::askKendalaDecision, vm::resolveKendala)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminKendalaSheet(item: AdminKendalaItem, cancelDecision: Boolean?, saving: Boolean, onDismiss: () -> Unit, onDecision: (Boolean?) -> Unit, onConfirm: () -> Unit) {
    val i = item.interest
    val k = i.kendala ?: return
    val c = AppGraph.repository.commodity(item.offer.komoditasId)
    if (cancelDecision != null && i.kendalaTerbuka) {
        ConfirmSheet(
            title = if (cancelDecision) "Batalkan transaksi?" else "Lanjutkan pesanan?",
            message = if (cancelDecision) "Pesanan dibatalkan dengan alasan ${k.alasan}. Tugas Mitra yang belum terkirim ikut dibatalkan. Stok barang yang sudah dijemput tidak dikembalikan. Penjual mengembalikan pembayaran ke pembeli lewat WhatsApp." else "Kendala ditutup dan status pesanan tetap ${i.status.label.lowercase()}. Keputusan dapat dilihat pembeli dan penjual.",
            confirmText = "Ya, Putuskan",
            danger = cancelDecision,
            loading = saving,
            onConfirm = onConfirm,
            onDismiss = { onDecision(null) },
        )
    } else {
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 20.dp).verticalScroll(rememberScrollState())) {
                Text("Kendala ${item.delivery?.kode ?: i.id}", style = MaterialTheme.typography.titleLarge)
                SummaryRow("Penawaran", item.offer.judul)
                SummaryRow("Jumlah", "${i.jumlah} ${c.satuan}")
                SummaryRow("Total barang", i.totalBarang.rupiah())
                SummaryRow("Status pesanan", i.status.label)
                SummaryRow("Penjual", item.seller?.namaTampil.orEmpty())
                SummaryRow("Pembeli", item.buyer?.namaTampil.orEmpty())
                SummaryRow("Pelapor", "${item.reporter?.namaTampil} (${k.pelapor.label})")
                SummaryRow("Alasan", k.alasan)
                SummaryRow("Catatan", k.catatan.ifBlank { "Tidak ada catatan" })
                if (k.adaFoto) {
                    Text("Foto bukti", style = MaterialTheme.typography.titleSmall)
                    CommodityImage(c.gambar, modifier = Modifier.fillMaxWidth().height(180.dp),
                        shape = MaterialTheme.shapes.medium, source = k.fotoUri, contentDescription = "Foto bukti kendala")
                } else Text("Tanpa foto bukti", style = MaterialTheme.typography.bodySmall)
                KendalaInfo(i)
                Spacer(Modifier.height(16.dp))
                if (i.kendalaTerbuka) {
                    PrimaryButton("Lanjutkan pesanan", { onDecision(false) })
                    Spacer(Modifier.height(10.dp))
                    OutlinedToneButton("Batalkan transaksi", { onDecision(true) }, TaniTheme.colors.danger)
                }
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Tutup", onDismiss)
            }
        }
    }
}
