package org.umn.tanipadu.ui.screens.mitra

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.umn.tanipadu.data.*
import org.umn.tanipadu.ui.components.*
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.angka
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.HorizontalDivider
import org.umn.tanipadu.ui.theme.Tone
import org.umn.tanipadu.util.bukaWhatsApp
import org.umn.tanipadu.util.bukaPeta
import org.umn.tanipadu.util.rupiah
import org.umn.tanipadu.util.sedang
import org.umn.tanipadu.util.pendek

enum class DeliveryProofType {
    JEMPUT,
    ANTAR,
    GAGAL,
}

private data class MitraControls(
    val loading: Boolean = true,
    val reportId: String? = null,
    val reason: String = "",
    val failurePhoto: String? = null,
    val error: String? = null,
    val saving: Boolean = false,
)

data class MitraUi(
    val loading: Boolean = true,
    val user: Profile? = null,
    val ready: Boolean = true,
    val deliveries: List<Delivery> = emptyList(),
    val reportId: String? = null,
    val reason: String = "",
    val failurePhoto: String? = null,
    val error: String? = null,
    val saving: Boolean = false,
    val pendingCancelIds: Set<String> = emptySet(),
    val unpaidIds: Set<String> = emptySet(),
) {
    val active get() = deliveries.filter { it.status in setOf(DeliveryStatus.MENUNGGU_DIJEMPUT, DeliveryStatus.DALAM_PERJALANAN) }
    val routeDeliveries get() = active.filter { it.tanggalJemput <= SampleData.today && it.interestId !in pendingCancelIds && it.interestId !in unpaidIds }
    val next get() = routeStops(routeDeliveries).firstOrNull()?.delivery
    val pendapatan get() = deliveries.filter { it.status == DeliveryStatus.TERKIRIM }.sumOf { it.ongkir }
}

class MitraViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val controls = MutableStateFlow(MitraControls())
    private val identity = combine(repo.currentUserId, repo.profiles) { id, users -> users.firstOrNull { it.id == id } }
    val state: StateFlow<MitraUi> = combine(controls, identity, repo.mitraReady, repo.deliveries, repo.interests) { c, user, ready, deliveries, interests ->
        MitraUi(c.loading, user, ready[user?.id] == true, deliveries.filter { it.mitraId == user?.id }, c.reportId, c.reason, c.failurePhoto, c.error, c.saving,
            interests.filter { it.mintaBatal != null }.map { it.id }.toSet(),
            interests.filter { !it.dibayar }.map { it.id }.toSet())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MitraUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> controls.update { it.copy(loading = value) } } }
    }

    fun setReady(value: Boolean) {
        if (controls.value.saving) return
        viewModelScope.launch {
            val result = save { repo.setMitraReady(value) }
            controls.update { it.copy(error = (result as? ActionResult.Error)?.message) }
        }
    }
    suspend fun saveProof(id: String, pickup: Boolean, path: String) = save { repo.saveDeliveryProof(id, pickup, path) }
    fun contact(delivery: Delivery) = repo.deliveryContact(delivery, delivery.status == DeliveryStatus.MENUNGGU_DIJEMPUT)
    fun contactFor(delivery: Delivery, pickup: Boolean) = repo.deliveryContact(delivery, pickup)
    suspend fun advance(id: String) = save { repo.confirmDeliveryProgress(id) }
    val positionFailed = repo.positionFailed
    suspend fun sharePosition() = repo.shareTripPositions()

    private suspend fun save(action: suspend () -> ActionResult): ActionResult {
        if (controls.value.saving) return ActionResult.Error("Perubahan sedang disimpan.")
        controls.update { it.copy(saving = true) }
        return try {
            action()
        } finally {
            controls.update { it.copy(saving = false) }
        }
    }
    fun openReport(id: String) = controls.update { it.copy(reportId = id, reason = "", failurePhoto = null, error = null) }
    fun closeReport() = controls.update { it.copy(reportId = null, error = null) }
    fun setReason(reason: String) = controls.update { it.copy(reason = reason, error = null) }
    fun saveFailureProof(id: String, path: String): ActionResult {
        val delivery = repo.deliveries.value.firstOrNull { it.id == id && it.mitraId == repo.currentUserId.value }
            ?: return ActionResult.Error("Pengiriman tidak ditemukan.")
        if (delivery.status != DeliveryStatus.DALAM_PERJALANAN || controls.value.reportId != id) {
            return ActionResult.Error("Laporan gagal antar sudah tidak tersedia.")
        }
        controls.update { it.copy(failurePhoto = path, error = null) }
        return ActionResult.Ok
    }
    fun submitReport() {
        val c = controls.value
        val id = c.reportId ?: return
        if (c.saving) return
        viewModelScope.launch {
            val result = save { repo.reportDeliveryFailure(id, c.reason, c.failurePhoto) }
            controls.update {
                if (result is ActionResult.Error) it.copy(error = result.message)
                else it.copy(reportId = null, reason = "", failurePhoto = null, error = null)
            }
        }
    }
}

@Composable
fun deliveryTone(status: DeliveryStatus): Tone = when (status) {
    DeliveryStatus.MENUNGGU_DIJEMPUT -> TaniTheme.colors.warning
    DeliveryStatus.DALAM_PERJALANAN -> TaniTheme.colors.info
    DeliveryStatus.TERKIRIM -> TaniTheme.colors.success
    DeliveryStatus.DIBATALKAN -> TaniTheme.colors.neutral
}

private fun Delivery.statusText(waitingPayment: Boolean = false) = when {
    status == DeliveryStatus.DIBATALKAN -> "Dibatalkan"
    status == DeliveryStatus.MENUNGGU_DIJEMPUT && waitingPayment -> "Menunggu pembayaran"
    status == DeliveryStatus.MENUNGGU_DIJEMPUT && tanggalJemput > SampleData.today -> "Terjadwal ${tanggalJemput.sedang()}"
    menungguAntarUlang -> "Menunggu antar ulang"
    else -> status.label
}

private fun deliveryDate(date: java.time.LocalDate?): String = when (date) {
    null -> "Tanggal belum tercatat"
    SampleData.today -> "Hari ini"
    SampleData.today.minusDays(1) -> "Kemarin"
    else -> date.sedang()
}

private fun deliveryDateShort(date: java.time.LocalDate?): String = when (date) {
    null, SampleData.today, SampleData.today.minusDays(1) -> deliveryDate(date)
    else -> date.pendek()
}

@Composable
fun MitraHomeScreen(onDelivery: (String) -> Unit, onTasks: () -> Unit, onRoute: () -> Unit, onAccount: () -> Unit, vm: MitraViewModel = viewModel()) {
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
                        Box(Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onAccount).semantics { contentDescription = "Buka akun Mitra" }) {
                            InitialsAvatar(user.initials, 48.dp, TaniTheme.colors.success.copy(container = MaterialTheme.colorScheme.surface))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.clip(MaterialTheme.shapes.extraLarge).background(TaniTheme.colors.onHero.copy(alpha = 0.18f)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Inventory2, null, tint = TaniTheme.colors.onHero, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${s.active.size} tugas aktif · ${s.active.count { it.status == DeliveryStatus.MENUNGGU_DIJEMPUT }} belum dijemput", style = MaterialTheme.typography.labelMedium, color = TaniTheme.colors.onHero)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(20.dp))
                TaniCard(tone = if (s.ready) TaniTheme.colors.success else TaniTheme.colors.neutral) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Siap Menerima Tugas", style = MaterialTheme.typography.titleSmall)
                            Text(if (s.ready) "Aktif" else "Dijeda", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(s.ready, vm::setReady, enabled = !s.saving && s.user?.terverifikasi == true, modifier = Modifier.semantics { contentDescription = "Siap menerima tugas" })
                    }
                }
                Spacer(Modifier.height(12.dp))
                s.error?.let { InfoBanner(it, TaniTheme.colors.danger, Icons.Outlined.Info) }
                if (s.loading) ListSkeleton(1, 44.dp)
                else s.next?.let { d ->
                    TaniCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Tugas berikutnya", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Pill(d.statusText(d.interestId in s.unpaidIds), deliveryTone(d.status))
                        }
                        Spacer(Modifier.height(12.dp))
                        DeliveryContent(d, showStatus = false, waitingPayment = d.interestId in s.unpaidIds)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToneButton("Lihat Rute", onRoute, TaniTheme.colors.success, Modifier.weight(1f), icon = Icons.Outlined.Navigation, filled = true, height = 48.dp)
                            SecondaryButton("Update Status", { onDelivery(d.id) }, Modifier.weight(1f))
                        }
                    }
                } ?: EmptyState("Belum ada rute hari ini", "Jadwal berikutnya ada di Tugas.", Icons.Outlined.LocalShipping)
                if (s.routeDeliveries.any { it.status == DeliveryStatus.MENUNGGU_DIJEMPUT }) {
                    Spacer(Modifier.height(12.dp))
                    InfoBanner("${s.routeDeliveries.count { it.status == DeliveryStatus.MENUNGGU_DIJEMPUT }} panen siap dijemput hari ini", TaniTheme.colors.warning, Icons.Outlined.Warning)
                }
                SectionTitle("Riwayat Pengiriman", "Semua", onTasks)
                TaniCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        MitraStat("${s.active.count { it.status == DeliveryStatus.MENUNGGU_DIJEMPUT }}", "Jemput", Modifier.weight(1f))
                        VerticalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MitraStat("${s.active.count { it.status == DeliveryStatus.DALAM_PERJALANAN }}", "Jalan", Modifier.weight(1f))
                        VerticalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MitraStat("${s.deliveries.count { it.status == DeliveryStatus.TERKIRIM }}", "Terkirim", Modifier.weight(1f))
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ongkir terkumpul", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(s.pendapatan.rupiah(), style = MaterialTheme.typography.titleMedium.angka(), color = TaniTheme.colors.harvest.onContainer)
                    }
                }
                val following = s.active.filter { it.id != s.next?.id }
                if (following.isNotEmpty()) SectionTitle("Tugas berikutnya lagi")
                following.forEach { d ->
                    DeliveryCard(d, waitingPayment = d.interestId in s.unpaidIds) { onDelivery(d.id) }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun MitraStat(value: String, label: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.angka(), modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun DeliveryContent(d: Delivery, showStatus: Boolean = true, waitingPayment: Boolean = false) {
    if (d.id in LocalPendingDeliveries.current) PendingSyncLabel()
    val c = AppGraph.repository.commodity(d.komoditasId)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CommodityImage(c.gambar, 44.dp, source = c.gambarUrl)
        Column(Modifier.weight(1f)) {
            Text("${d.kode} · ${c.nama}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val schedule = when (d.status) {
                DeliveryStatus.TERKIRIM -> "Tiba ${deliveryDateShort(d.tanggalTerkirim)}"
                DeliveryStatus.DIBATALKAN -> "Tidak jadi diantar"
                DeliveryStatus.MENUNGGU_DIJEMPUT -> "Jemput ${deliveryDateShort(d.tanggalJemput)}"
                DeliveryStatus.DALAM_PERJALANAN -> if (d.menungguAntarUlang) "Menunggu antar ulang" else "Dalam perjalanan"
            }
            Text("${d.jumlah} · $schedule", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showStatus) Pill(d.statusText(waitingPayment), deliveryTone(d.status))
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.LocationOn, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(d.dari, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.padding(horizontal = 8.dp).size(14.dp))
        Text(d.ke, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
    }
}

@Composable
private fun DeliveryCard(d: Delivery, waitingPayment: Boolean = false, onClick: () -> Unit) {
    TaniCard(onClick = onClick, contentPadding = PaddingValues(16.dp), chevron = true, modifier = Modifier.alpha(if (d.status == DeliveryStatus.DIBATALKAN) 0.65f else 1f)) {
        DeliveryContent(d, waitingPayment = waitingPayment)
        if (d.status == DeliveryStatus.DIBATALKAN) Text("Alasan: ${d.alasanBatal}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun MitraTasksScreen(onDelivery: (String) -> Unit, vm: MitraViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Tugas", "${s.active.size} aktif · ${s.deliveries.count { it.status == DeliveryStatus.TERKIRIM }} selesai")
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when {
                s.loading -> item { ListSkeleton(3, 44.dp) }
                s.deliveries.isEmpty() -> item { EmptyState("Belum ada tugas", "", Icons.Outlined.LocalShipping) }
                else -> {
                    items(s.active.sortedWith(compareBy<Delivery> { it.tanggalJemput }.thenBy { it.jadwalJemput }), key = { it.id }) { d -> DeliveryCard(d, waitingPayment = d.interestId in s.unpaidIds) { onDelivery(d.id) } }
                    if (s.deliveries.any { it.status == DeliveryStatus.DIBATALKAN }) {
                        item { SectionTitle("Dibatalkan") }
                        items(s.deliveries.filter { it.status == DeliveryStatus.DIBATALKAN }, key = { it.id }) { d -> DeliveryCard(d, waitingPayment = d.interestId in s.unpaidIds) { onDelivery(d.id) } }
                    }
                    if (s.deliveries.any { it.status == DeliveryStatus.TERKIRIM }) {
                        item { SectionTitle("Selesai") }
                        items(s.deliveries.filter { it.status == DeliveryStatus.TERKIRIM }, key = { it.id }) { d -> DeliveryCard(d, waitingPayment = d.interestId in s.unpaidIds) { onDelivery(d.id) } }
                    }
                }
            }
        }
    }
}

private data class RouteStop(val delivery: Delivery, val pickup: Boolean, val time: String) {
    val id get() = "${delivery.id}-$pickup"
}

private fun routeStops(deliveries: List<Delivery>): List<RouteStop> = deliveries
    .sortedWith(compareBy<Delivery> { it.status != DeliveryStatus.DALAM_PERJALANAN }
        .thenBy { it.tanggalJemput }.thenBy(nullsLast()) { it.jadwalJemput.takeIf(String::isNotBlank) }.thenBy { it.id })
    .flatMap { delivery ->
        val dropOff = RouteStop(delivery, false, delivery.jadwalAntar.takeUnless { delivery.menungguAntarUlang }.orEmpty())
        if (delivery.status == DeliveryStatus.MENUNGGU_DIJEMPUT) {
            listOf(RouteStop(delivery, true, delivery.jadwalJemput), dropOff)
        } else listOf(dropOff)
    }
    .sortedWith(compareBy<RouteStop> { it.delivery.tanggalJemput }
        .thenBy { it.time.ifBlank { "99.99" } }
        .thenBy { !it.pickup }
        .thenBy { it.delivery.id })

@Composable
fun MitraRouteScreen(onDelivery: (String) -> Unit, vm: MitraViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val stops = routeStops(s.routeDeliveries)
    val next = stops.firstOrNull()
    val pins = stops.mapIndexedNotNull { index, stop ->
        vm.contactFor(stop.delivery, stop.pickup)?.let { contact ->
            val title = if (stop.pickup) "Jemput · ${stop.delivery.penjual}" else "Antar · ${stop.delivery.pembeli}"
            MapPin(stop.id, "${index + 1}. $title", contact.gpsLat ?: contact.lat, contact.gpsLng ?: contact.lng)
        }
    }.filter { it.lat != 0.0 || it.lng != 0.0 }
    val nextPin = pins.firstOrNull { it.id == next?.id }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Rute Hari Ini", "${stops.size} titik tersisa")
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (s.loading) item { ListSkeleton(2, 64.dp) }
            else if (stops.isEmpty()) item { EmptyState("Rute kosong", "Tidak ada tugas aktif hari ini.", Icons.Outlined.Navigation) }
            else {
                item {
                    TaniCard(contentPadding = PaddingValues(0.dp)) {
                        Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)) {
                            if (pins.isEmpty()) MapUnavailable(null, "Koordinat pengiriman belum tersedia.")
                            else TaniMap(200.dp, pins)
                        }
                    }
                }
                item {
                    TaniCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        stops.forEachIndexed { index, stop ->
                            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onDelivery(stop.delivery.id) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stop.time.ifBlank { "—" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
                                Icon(if (stop.pickup) Icons.Outlined.Inventory2 else Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${index + 1}. ${if (stop.pickup) stop.delivery.penjual else stop.delivery.ke}", style = MaterialTheme.typography.titleSmall)
                                    Text("${if (stop.pickup) "Jemput" else "Antar"} ${AppGraph.repository.commodity(stop.delivery.komoditasId).nama} ${stop.delivery.jumlah}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (index < stops.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                if (next != null) item {
                    if (nextPin != null) {
                        PrimaryButton("Navigasi ke titik berikutnya", { bukaPeta(context, nextPin.lat, nextPin.lng, petunjukArah = true) }, icon = Icons.Outlined.Navigation)
                    } else {
                        SecondaryButton("Buka detail pemberhentian", { onDelivery(next.delivery.id) }, icon = Icons.Outlined.LocationOn)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryDetailScreen(
    deliveryId: String,
    onBack: () -> Unit,
    onCompleted: (String) -> Unit,
    onOpenCamera: (String, DeliveryProofType) -> Unit,
    fotoResult: String?,
    proofTypeResult: DeliveryProofType?,
    onFotoConsumed: () -> Unit,
    vm: MitraViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d = s.deliveries.firstOrNull { it.id == deliveryId }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var previewProof by rememberSaveable(deliveryId) { mutableStateOf<String?>(null) }
    fun feedback(result: ActionResult, success: String) {
        scope.launch { snackbar.showSnackbar(if (result is ActionResult.Error) result.message else success) }
    }
    LaunchedEffect(fotoResult, proofTypeResult) {
        if (fotoResult != null && proofTypeResult != null) {
            val result = when (proofTypeResult) {
                DeliveryProofType.JEMPUT -> vm.saveProof(deliveryId, true, fotoResult)
                DeliveryProofType.ANTAR -> vm.saveProof(deliveryId, false, fotoResult)
                DeliveryProofType.GAGAL -> vm.saveFailureProof(deliveryId, fotoResult)
            }
            onFotoConsumed()
            feedback(result, when (proofTypeResult) {
                DeliveryProofType.JEMPUT -> "Foto bukti jemput tersimpan"
                DeliveryProofType.ANTAR -> "Foto bukti antar tersimpan"
                DeliveryProofType.GAGAL -> "Foto bukti gagal antar tersimpan"
            })
        }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader(d?.let { "${it.kode} · ${AppGraph.repository.commodity(it.komoditasId).nama}" } ?: "Pengiriman", d?.let { "${it.jumlah} · ${it.dari} ke ${it.ke}" }, onBack = onBack)
        if (s.loading) { Box(Modifier.padding(24.dp)) { ListSkeleton(2, 48.dp) }; return@Column }
        if (d == null) {
            if (s.loading) ListSkeleton(2, 44.dp)
            else EmptyState("Pengiriman tidak ditemukan", "", Icons.Outlined.LocalShipping)
            return@Column
        }
        if (d.status == DeliveryStatus.DIBATALKAN) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                InfoBanner("Pengiriman dibatalkan: ${d.alasanBatal}", TaniTheme.colors.neutral, Icons.Outlined.Cancel)
                TaniCard {
                    DeliveryContent(d)
                    SummaryRow("Penjual", d.penjual)
                    SummaryRow("Pembeli", d.pembeli)
                    SummaryRow("Status", "Dibatalkan")
                }
            }
            return@Column
        }
        val waitingPayment = d.status == DeliveryStatus.MENUNGGU_DIJEMPUT && d.interestId in s.unpaidIds
        val waitingCancel = d.interestId in s.pendingCancelIds
        val futurePickup = d.status == DeliveryStatus.MENUNGGU_DIJEMPUT && d.tanggalJemput > SampleData.today
        val tracking = d.status == DeliveryStatus.DALAM_PERJALANAN
        var locationAllowed by remember {
            mutableStateOf(
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                    androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED,
            )
        }
        val shareFailed by vm.positionFailed.collectAsStateWithLifecycle()
        val askLocation = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
        ) { grants ->
            locationAllowed = grants.values.any { it }
            if (locationAllowed) scope.launch { vm.sharePosition() }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            TaniCard {
                val asal = vm.contactFor(d, true)
                val tujuan = vm.contactFor(d, false)
                DeliveryAddress("Jemput", asal?.desa ?: "${d.dari}, Tangerang", d.penjual, Icons.Outlined.LocationOn, asal?.alamat.orEmpty())
                DeliveryAddress("Antar", tujuan?.desa ?: "${d.ke}, Tangerang", d.pembeli, Icons.Outlined.LocationOn, tujuan?.alamat.orEmpty())
                DeliveryAddress("Jadwal jemput", "${d.tanggalJemput.sedang()}${d.jadwalJemput.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}", d.statusText(waitingPayment), Icons.Outlined.Schedule)
                val arrival = if (d.status == DeliveryStatus.TERKIRIM) {
                    listOf(deliveryDate(d.tanggalTerkirim), d.waktuTerkirim).filter { it.isNotBlank() }.joinToString(" · ")
                } else if (d.menungguAntarUlang) "Menunggu jadwal antar ulang" else d.jadwalAntar.ifBlank { "Jam antar belum ditentukan" }
                DeliveryAddress(if (d.status == DeliveryStatus.TERKIRIM) "Tiba" else "Jadwal antar", arrival, d.statusText(waitingPayment), Icons.Outlined.Schedule)
            }
            if (waitingPayment) {
                Spacer(Modifier.height(12.dp))
                InfoBanner("Tunggu penjual konfirmasi pembayaran", TaniTheme.colors.warning, Icons.Outlined.Info)
            }
            if (waitingCancel) {
                Spacer(Modifier.height(12.dp))
                InfoBanner("Ada permintaan batal, tunggu penjual", TaniTheme.colors.warning, Icons.Outlined.Info)
            }
            if (futurePickup) {
                Spacer(Modifier.height(12.dp))
                InfoBanner("Bisa dijemput mulai ${d.tanggalJemput.sedang()}", TaniTheme.colors.info, Icons.Outlined.Schedule)
            }
            if (tracking) {
                Spacer(Modifier.height(12.dp))
                when {
                    !locationAllowed -> {
                        InfoBanner("Izinkan lokasi supaya pembeli bisa melihat posisimu di peta.", TaniTheme.colors.warning, Icons.Outlined.LocationOn)
                        Spacer(Modifier.height(8.dp))
                        SoftButton("Izinkan lokasi", {
                            askLocation.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION))
                        }, icon = Icons.Outlined.LocationOn)
                    }
                    shareFailed -> InfoBanner("Posisi belum terkirim. Pastikan GPS menyala.", TaniTheme.colors.warning, Icons.Outlined.LocationOn)
                    else -> InfoBanner(
                        d.posisiWaktu?.let { "Posisimu dibagikan ke pembeli tiap 2 menit selama aplikasi terbuka. Terakhir pukul $it." } ?: "Posisimu dibagikan ke pembeli tiap 2 menit selama aplikasi terbuka.",
                        TaniTheme.colors.info, Icons.Outlined.LocationOn,
                    )
                }
            }
            if (d.menungguAntarUlang) {
                Spacer(Modifier.height(12.dp))
                InfoBanner("${d.alasanGagal}. Atur antar ulang dengan pembeli.", TaniTheme.colors.warning, Icons.Outlined.Warning)
            }
            SectionTitle("Status pengiriman")
            TaniCard {
                TimelineRow("Tugas diterima", deliveryDate(d.tanggalDiterima), true)
                TimelineRow(
                    "Dijemput dari penjual",
                    if (d.tanggalDijemput == null) "Menunggu penjemputan"
                    else listOf(deliveryDate(d.tanggalDijemput), d.waktuJemput).filter { it.isNotBlank() }.joinToString(" · "),
                    d.tanggalDijemput != null,
                )
                TimelineRow(if (d.menungguAntarUlang) "Menunggu antar ulang" else "Dalam perjalanan", if (d.status == DeliveryStatus.DALAM_PERJALANAN) "Sekarang" else "", d.status != DeliveryStatus.MENUNGGU_DIJEMPUT, active = d.status == DeliveryStatus.DALAM_PERJALANAN)
                TimelineRow(
                    "Terkirim ke pembeli",
                    if (d.tanggalTerkirim == null) "Menunggu konfirmasi pengantaran"
                    else listOf(deliveryDate(d.tanggalTerkirim), d.waktuTerkirim).filter { it.isNotBlank() }.joinToString(" · "),
                    d.status == DeliveryStatus.TERKIRIM,
                )
            }
            Spacer(Modifier.height(12.dp))
            TaniCard(contentPadding = PaddingValues(16.dp)) {
                Text("Bukti foto (Kamera)", style = MaterialTheme.typography.titleSmall)
                val pickupPhoto = !d.fotoJemputUri.isNullOrBlank()
                val deliveryPhoto = !d.fotoAntarUri.isNullOrBlank()
                PhotoProofRow("Foto saat dijemput", pickupPhoto, d.status == DeliveryStatus.MENUNGGU_DIJEMPUT && !waitingCancel && !futurePickup && !waitingPayment) { if (pickupPhoto) previewProof = DeliveryProofType.JEMPUT.name else onOpenCamera(d.komoditasId, DeliveryProofType.JEMPUT) }
                PhotoProofRow("Foto saat diantar", deliveryPhoto, d.status == DeliveryStatus.DALAM_PERJALANAN) { if (deliveryPhoto) previewProof = DeliveryProofType.ANTAR.name else onOpenCamera(d.komoditasId, DeliveryProofType.ANTAR) }
                if (!d.fotoGagalUri.isNullOrBlank()) PhotoProofRow("Foto gagal antar", true, false) { previewProof = DeliveryProofType.GAGAL.name }
            }
            if (d.status == DeliveryStatus.DALAM_PERJALANAN) TextButton(onClick = { vm.openReport(d.id) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Gagal antar? Laporkan", color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
        }
        Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(horizontal = 24.dp, vertical = 12.dp)) {
            if (d.status != DeliveryStatus.TERKIRIM) {
                val proofReady = if (d.status == DeliveryStatus.MENUNGGU_DIJEMPUT) !d.fotoJemputUri.isNullOrBlank() else !d.fotoAntarUri.isNullOrBlank()
                val number = vm.contact(d)?.whatsapp.orEmpty()
                val pickup = d.status == DeliveryStatus.MENUNGGU_DIJEMPUT
                val blocked = waitingCancel || futurePickup || waitingPayment
                if (!proofReady && !blocked) Text("Foto barang ${if (pickup) "saat dijemput" else "saat diterima pembeli"} dulu, baru bisa ditandai ${if (pickup) "dijemput" else "terkirim"}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 10.dp))
                if (number.isBlank()) PriceNote("Nomor WhatsApp kontak pengiriman belum tersedia.")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (number.isNotBlank()) SecondaryButton("Hubungi", {
                        bukaWhatsApp(context, number, "Halo, saya mitra Tani Padu untuk pengiriman ${d.kode} (${d.jumlah}).")
                    }, Modifier.weight(1f), icon = Icons.Outlined.ChatBubbleOutline)
                    if (!proofReady && !blocked) PrimaryButton(if (pickup) "Foto bukti jemput" else "Foto bukti antar", {
                        onOpenCamera(d.komoditasId, if (pickup) DeliveryProofType.JEMPUT else DeliveryProofType.ANTAR)
                    }, Modifier.weight(1f), icon = Icons.Outlined.PhotoCamera)
                    else PrimaryButton(if (pickup) "Tandai Dijemput" else "Tandai Terkirim", {
                        scope.launch {
                            val result = vm.advance(d.id)
                            if (result == ActionResult.Ok && d.status == DeliveryStatus.DALAM_PERJALANAN) onCompleted(d.id)
                            else feedback(result, "Barang sudah dijemput. Lanjutkan ke alamat pembeli.")
                        }
                    }, Modifier.weight(1f), enabled = proofReady && !blocked,
                        loading = s.saving, icon = Icons.Filled.Check)
                }
            } else PrimaryButton("Lihat ringkasan pengiriman", { onCompleted(d.id) })
        }
    }
    val previewType = DeliveryProofType.entries.firstOrNull { it.name == previewProof }
    if (previewType != null && d != null) {
        val canRetake = when (previewType) {
            DeliveryProofType.JEMPUT -> d.status == DeliveryStatus.MENUNGGU_DIJEMPUT && d.tanggalJemput <= SampleData.today && d.interestId !in s.pendingCancelIds && d.interestId !in s.unpaidIds
            DeliveryProofType.ANTAR -> d.status == DeliveryStatus.DALAM_PERJALANAN
            DeliveryProofType.GAGAL -> s.reportId == d.id && d.status == DeliveryStatus.DALAM_PERJALANAN
        }
        ModalBottomSheet(onDismissRequest = { previewProof = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Pratinjau foto bukti · ${d.kode}", style = MaterialTheme.typography.titleLarge)
                val photo = when (previewType) {
                    DeliveryProofType.JEMPUT -> d.fotoJemputUri
                    DeliveryProofType.ANTAR -> d.fotoAntarUri
                    DeliveryProofType.GAGAL -> s.failurePhoto ?: d.fotoGagalUri
                }
                CommodityImage(AppGraph.repository.commodity(d.komoditasId).gambar,
                    modifier = Modifier.fillMaxWidth().height(220.dp), shape = MaterialTheme.shapes.medium,
                    source = photo, contentDescription = "Foto bukti ${previewType.name.lowercase()}")
                Text("Foto bukti tersimpan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (canRetake) SecondaryButton("Ambil ulang foto", { previewProof = null; onOpenCamera(d.komoditasId, previewType) }, icon = Icons.Outlined.PhotoCamera)
                PrimaryButton("Tutup pratinjau", { previewProof = null })
            }
        }
    }
    if (s.reportId == d?.id && d != null && d.status == DeliveryStatus.DALAM_PERJALANAN && previewType == null) {
        ConfirmSheet("Laporkan gagal antar", "${d.kode} · ${AppGraph.repository.commodity(d.komoditasId).nama} ${d.jumlah} ke ${d.pembeli}.", "Kirim Laporan", vm::submitReport, vm::closeReport, danger = true, confirmEnabled = s.reason.isNotBlank() && s.failurePhoto != null, loading = s.saving) {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                listOf("Pembeli tidak di tempat" to "Dijadwalkan antar ulang.", "Barang ditolak pembeli" to "Admin dan penjual diberi tahu.", "Alamat tidak ditemukan" to "Hubungi pembeli untuk lokasi yang benar.").forEach { (title, subtitle) ->
                    ReasonOption(title, subtitle, s.reason == title, { vm.setReason(title) })
                }
                ToneButton(if (s.failurePhoto != null) "Ambil ulang foto bukti" else "Ambil foto bukti (wajib)", { onOpenCamera(d.komoditasId, DeliveryProofType.GAGAL) }, if (s.failurePhoto != null) TaniTheme.colors.success else TaniTheme.colors.warning, icon = Icons.Outlined.PhotoCamera)
                if (s.failurePhoto != null) PhotoProofRow("Foto bukti gagal antar", true, true) { previewProof = DeliveryProofType.GAGAL.name }
                if (s.error != null) Text(s.error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun DeliveryAddress(label: String, address: String, name: String, icon: androidx.compose.ui.graphics.vector.ImageVector, detail: String = "") {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, TaniTheme.colors.success, 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(address, style = MaterialTheme.typography.titleSmall)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall)
            Text(name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TimelineRow(title: String, subtitle: String, done: Boolean, active: Boolean = false) {
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (active) Icons.Outlined.LocalShipping else if (done) Icons.Filled.Check else Icons.Outlined.RadioButtonUnchecked, null, tint = if (active) TaniTheme.colors.info.main else if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PhotoProofRow(title: String, saved: Boolean, enabled: Boolean, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(enabled = enabled || saved, onClick = onSave).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(if (saved) Icons.Filled.Check else Icons.Outlined.PhotoCamera, if (saved) TaniTheme.colors.success else TaniTheme.colors.neutral, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(if (saved) "Tersimpan · ketuk untuk pratinjau" else if (enabled) "Ketuk untuk ambil foto bukti" else "Menunggu tahap pengiriman tersedia", style = MaterialTheme.typography.bodySmall, color = if (saved) TaniTheme.colors.success.main else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DeliveryCompletedScreen(deliveryId: String, onTasks: () -> Unit, onHome: () -> Unit, vm: MitraViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d = s.deliveries.firstOrNull { it.id == deliveryId }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        IconBadge(Icons.Filled.Check, TaniTheme.colors.success, 104.dp, MaterialTheme.shapes.extraLarge)
        Text("Pengiriman selesai", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
        if (d == null || d.status != DeliveryStatus.TERKIRIM) {
            Text(if (s.loading) "Memuat pengiriman..." else "Pengiriman ini belum selesai atau sudah tidak tersedia.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 20.dp))
        } else {
            Text("${AppGraph.repository.commodity(d.komoditasId).nama} ${d.jumlah} sudah sampai di ${d.pembeli}. Penjual dan pembeli langsung dapat kabar.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 20.dp))
            TaniCard {
                SummaryRow("Pengiriman", "${d.kode} · ${AppGraph.repository.commodity(d.komoditasId).nama}")
                SummaryRow("Jumlah", d.jumlah)
                SummaryRow("Rute", "${d.dari} → ${d.ke}")
                SummaryRow("Tiba", "${deliveryDate(d.tanggalTerkirim)}, ${d.waktuTerkirim}")
                SummaryRow("Status", "Terkirim", TaniTheme.colors.success.main)
            }
            Text("Bukti tersimpan. Pesanan jadi Selesai.", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
        }
        Spacer(Modifier.height(48.dp))
        PrimaryButton("Lihat Tugas Lain", onTasks)
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Kembali ke Beranda", onHome)
        Spacer(Modifier.height(24.dp))
    }
}
