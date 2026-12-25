package org.umn.tanipadu.ui.screens.seller

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.umn.tanipadu.data.ActionResult
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.Commodity
import org.umn.tanipadu.data.Interest
import org.umn.tanipadu.data.Offer
import org.umn.tanipadu.data.OfferStatus
import org.umn.tanipadu.data.OrderStatus
import org.umn.tanipadu.data.PriceSummary
import org.umn.tanipadu.data.Profile
import org.umn.tanipadu.data.SampleData
import org.umn.tanipadu.data.TaniRepository
import org.umn.tanipadu.ui.components.FieldState
import org.umn.tanipadu.util.Validators

data class SellerHomeUi(
    val loading: Boolean = true,
    val user: Profile? = null,
    val prices: List<PriceSummary> = emptyList(),
    val nextHarvest: Offer? = null,
    val pending: Int = 0,
    val activeOffers: Int = 0,
    val terjual: Map<String, Int> = emptyMap(),
    val pendapatan: Long = 0,
    val stok: Map<String, Int> = emptyMap(),
    val panen: List<Offer> = emptyList(),
)

class SellerHomeViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val loading = MutableStateFlow(true)

    val state: StateFlow<SellerHomeUi> = combine(loading, repo.currentUserId, repo.profiles, repo.offersWithPrices, repo.interests) { load, id, profiles, offers, interests ->
        val user = profiles.firstOrNull { it.id == id }
        val mine = offers.filter { it.penjualId == id }
        val myInterests = interests.filter { id != null && repo.orderOffer(it.offerId)?.penjualId == id }
        val deal = myInterests.filter { it.status in setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM, OrderStatus.SELESAI) }
        val paid = deal.filter { it.dibayar }
        val available = mine.filter(repo::offerAvailable)
        val featured = mine.firstOrNull { it.status == OfferStatus.AKTIF }?.komoditasId ?: "cabai"
        SellerHomeUi(
            loading = load,
            user = user,
            prices = listOf(featured, if (featured == "bawang") "beras" else "bawang").mapNotNull(repo::priceSummary),
            nextHarvest = mine.filter { it.status == OfferStatus.AKTIF && it.tanggalPanen != null && !it.tanggalPanen.isBefore(SampleData.today) }
                .minByOrNull { it.tanggalPanen!! },
            pending = myInterests.count { it.perluTindakanPenjual },
            activeOffers = available.size,
            terjual = paid.mapNotNull { order ->
                repo.orderOffer(order.offerId)?.let { repo.commodity(it.komoditasId).satuan to order.jumlah }
            }.groupBy({ it.first }, { it.second }).mapValues { (_, amounts) -> amounts.sum() },
            pendapatan = paid.sumOf { it.totalBarang },
            stok = available.groupBy { repo.commodity(it.komoditasId).satuan }
                .mapValues { (_, offers) -> offers.sumOf { it.stokTersedia } },
            panen = available.sortedBy { it.tanggalPanen ?: SampleData.today },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SellerHomeUi())

    init {
        viewModelScope.launch {
            repo.initialLoading.collect { loading.value = it }
        }
    }
}

data class SellOfferUi(
    val editId: String? = null,
    val komoditasId: String = "cabai",
    val jumlah: FieldState = FieldState(),
    val tanggal: LocalDate = SampleData.today,
    val foto: Int? = null,
    val fotoUri: String? = null,
    val offerVersion: String? = null,
    val originalHarvest: LocalDate? = null,
    val harvestChanged: Boolean = false,
    val terjual: Int = 0,
    val verified: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
    val done: Boolean = false,
    val showDatePicker: Boolean = false,
) {
    val hasPhoto: Boolean get() = foto != null || fotoUri != null
    val isEdit: Boolean get() = editId != null
    val minJumlah: Int get() = maxOf(1, terjual)
    val jumlahError: String? get() = Validators.wholeNumber(jumlah.value, "Jumlah panen", min = minJumlah, max = 100_000)
    val tanggalError: String? get() = if (!isEdit && tanggal.isBefore(SampleData.today)) "Tanggal panen tidak boleh sebelum hari ini" else null
    val canSubmit: Boolean get() = jumlahError == null && tanggalError == null && verified && !saving && (!isEdit || offerVersion != null)
}

class SellOfferViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val offerId: String? = savedStateHandle["offerId"]
    private val presetKomoditas: String? = savedStateHandle["komoditasId"]
    private val _state = MutableStateFlow(initial())
    val state: StateFlow<SellOfferUi> = _state.asStateFlow()

    val commodities: List<Commodity> = repo.commodities

    private fun initial(): SellOfferUi {
        val verified = repo.currentUser()?.terverifikasi == true
        val offer = offerId?.let(repo::offer)
        if (offer == null) return SellOfferUi(
            editId = offerId,
            verified = verified,
            komoditasId = presetKomoditas?.takeIf { id -> repo.commodities.any { it.id == id } } ?: "cabai",
            error = offerId?.let { "Penawaran tidak ditemukan." },
        )
        return SellOfferUi(
            editId = offer.id,
            komoditasId = offer.komoditasId,
            jumlah = FieldState(offer.jumlahAwal.toString(), touched = true),
            tanggal = offer.tanggalPanen ?: SampleData.today,
            foto = offer.foto,
            fotoUri = offer.fotoUri,
            offerVersion = offer.versi,
            originalHarvest = offer.tanggalPanen,
            terjual = offer.terjual,
            verified = verified,
        )
    }

    fun unit(): String = repo.commodity(_state.value.komoditasId).satuan

    fun selectKomoditas(id: String) {
        if (_state.value.isEdit) return
        _state.update { it.copy(komoditasId = id, foto = null, fotoUri = null) }
    }

    fun onJumlah(v: String) = _state.update { it.copy(jumlah = FieldState(v, touched = true), error = null) }
    fun onTanggal(d: LocalDate) = _state.update { it.copy(tanggal = d, harvestChanged = true) }
    fun showDatePicker(show: Boolean) = _state.update { it.copy(showDatePicker = show) }
    fun onFoto(path: String?) = _state.update { it.copy(foto = null, fotoUri = path, error = null) }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }

            val c = repo.commodity(s.komoditasId)
            val result = if (s.editId != null) {
                val old = repo.offer(s.editId)
                val tanggal = if (s.harvestChanged) s.tanggal else s.originalHarvest
                repo.editOffer(s.editId, old?.judul ?: c.nama, s.jumlah.value.toInt(), tanggal, old?.deskripsi.orEmpty(), s.fotoUri, s.foto, checkNotNull(s.offerVersion))
            } else {
                repo.createOffer(s.komoditasId, c.nama, s.jumlah.value.toInt(), s.tanggal, "", s.fotoUri)
            }
            when (result) {
                ActionResult.Ok -> _state.update { it.copy(saving = false, done = true) }
                is ActionResult.Error -> _state.update { it.copy(saving = false, error = result.message) }
            }
        }
    }
}

enum class SalesFilter(val label: String) { SEMUA("Semua"), AKTIF("Aktif"), HABIS("Habis"), DITUTUP("Ditutup") }

data class SaleItem(val offer: Offer, val commodity: Commodity, val menunggu: Int, val pending: Boolean)

data class MySalesUi(
    val loading: Boolean = true,
    val filter: SalesFilter = SalesFilter.SEMUA,
    val items: List<SaleItem> = emptyList(),
    val counts: Map<SalesFilter, Int> = emptyMap(),
    val deleting: Offer? = null,
    val deleteReason: String? = null,
    val pendingDeletes: Int = 0,
    val saving: Boolean = false,
    val message: String? = null,
)

class MySalesViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val ui = MutableStateFlow(MySalesUi())

    val state: StateFlow<MySalesUi> = combine(ui, repo.currentUserId, repo.offersWithPrices, repo.interests, repo.offerSyncStatus) { u, id, offers, interests, sync ->
        val (pending, pendingDeletes) = sync
        val mine = offers.filter { it.penjualId == id }
        fun match(o: Offer, sf: SalesFilter) = when (sf) {
            SalesFilter.SEMUA -> true
            SalesFilter.AKTIF -> o.status == OfferStatus.AKTIF
            SalesFilter.HABIS -> o.status == OfferStatus.HABIS
            SalesFilter.DITUTUP -> o.status == OfferStatus.DITUTUP
        }
        u.copy(
            items = mine.filter { match(it, u.filter) }.map { o ->
                SaleItem(o, repo.commodity(o.komoditasId), interests.count { it.offerId == o.id && it.status == OrderStatus.MENUNGGU }, o.id in pending)
            },
            counts = SalesFilter.entries.associateWith { sf -> mine.count { match(it, sf) } },
            deleteReason = u.deleting?.let { item ->
                if (mine.none { it.id == item.id }) "Penawaran sudah tidak tersedia." else repo.deleteOfferReason(item.id)
            },
            pendingDeletes = pendingDeletes.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MySalesUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> ui.update { it.copy(loading = value) } } }
    }

    fun setFilter(f: SalesFilter) = ui.update { it.copy(filter = f) }
    fun askDelete(offer: Offer?) = ui.update { it.copy(deleting = offer) }
    fun consumeMessage() = ui.update { it.copy(message = null) }

    fun setClosed(id: String, closed: Boolean) = change { repo.setOfferClosed(id, closed) }

    fun confirmDelete() {
        val offer = ui.value.deleting ?: return
        change(removed = true) { repo.deleteOffer(offer.id) }
    }

    private fun change(removed: Boolean = false, action: suspend () -> ActionResult) {
        if (ui.value.saving) return
        ui.update { it.copy(saving = true, deleting = null) }
        viewModelScope.launch {
            val result = action()
            ui.update {
                it.copy(
                    saving = false,
                    message = when (result) {
                        is ActionResult.Error -> result.message
                        ActionResult.Ok -> if (removed) "Penjualan dihapus dari daftar." else null
                    },
                )
            }
        }
    }
}

data class IncomingItem(
    val interest: Interest,
    val offer: Offer,
    val commodity: Commodity,
    val buyer: Profile?,
    val price: PriceSummary?,
    val dijemput: Boolean,
    val gagalAntar: String? = null,
    val pengiriman: String? = null,
    val delivery: org.umn.tanipadu.data.Delivery? = null,
    val mitra: Profile? = null,
) {
    val adilPrice: Int? get() = price?.hargaHariIni
    val selisih: Int? get() = adilPrice?.let { interest.hargaTawar - it }
    val stokCukup: Boolean get() = interest.jumlah <= offer.stokTersedia
}

enum class CancelReason(val title: String, val subtitle: String, val stokKembali: Boolean) {
    GAGAL_PANEN("Gagal panen", "Hama, cuaca, atau hasil kurang. Stok dikurangi sesuai jumlah pesanan.", false),
    PEMBELI_BATAL("Pembeli minta batal", "Stok dikembalikan dan bisa ditawar pembeli lain.", true),
    LAINNYA("Alasan lain", "Stok dikembalikan. Tulis alasannya untuk pembeli.", true),
}

data class IncomingUi(
    val loading: Boolean = true,
    val focus: Offer? = null,
    val items: List<IncomingItem> = emptyList(),
    val accepting: IncomingItem? = null,
    val paying: IncomingItem? = null,
    val rejecting: IncomingItem? = null,
    val rejectReason: String = "",
    val cancelling: IncomingItem? = null,
    val cancelReason: CancelReason? = null,
    val cancelNote: String = "",
    val message: String? = null,
    val saving: Boolean = false,
) {
    val menunggu: Int get() = items.count { it.interest.status == OrderStatus.MENUNGGU }
    val diterima: Int get() = items.count { it.interest.status in setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM) }
    val ditolak: Int get() = items.count { it.interest.status == OrderStatus.DITOLAK }
    val selesai: Int get() = items.count { it.interest.status == OrderStatus.SELESAI }
    val cancelNoteError: String? get() = if (cancelReason == CancelReason.LAINNYA && cancelNote.isBlank()) "Tulis alasan pembatalan" else null
}

class IncomingViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val focusId: String? = savedStateHandle["offerId"]
    private val ui = MutableStateFlow(IncomingUi())

    val state: StateFlow<IncomingUi> = combine(ui, repo.currentUserId, repo.offersWithPrices, repo.interests, repo.deliveries) { u, id, offers, interests, deliveries ->
        val mine = offers.filter { it.penjualId == id }
        val order = listOf(OrderStatus.MENUNGGU, OrderStatus.DITERIMA, OrderStatus.DIKIRIM, OrderStatus.SELESAI, OrderStatus.DITOLAK, OrderStatus.DIBATALKAN)
        val items = interests.filter { i ->
            (focusId == null || i.offerId == focusId) && (mine.firstOrNull { it.id == i.offerId } ?: repo.orderOffer(i.offerId))?.penjualId == id
        }
            .sortedWith(compareBy({ it.mintaBatal == null }, { order.indexOf(it.status) }))
            .mapNotNull { i ->
                val o = offers.firstOrNull { it.id == i.offerId } ?: repo.orderOffer(i.offerId) ?: return@mapNotNull null
                IncomingItem(
                    interest = i,
                    offer = o,
                    commodity = repo.commodity(o.komoditasId),
                    buyer = repo.profile(i.pembeliId),
                    price = repo.priceSummary(o.komoditasId),
                    dijemput = deliveries.any { it.interestId == i.id && it.status in setOf(org.umn.tanipadu.data.DeliveryStatus.DALAM_PERJALANAN, org.umn.tanipadu.data.DeliveryStatus.TERKIRIM) },
                    delivery = deliveries.firstOrNull { it.interestId == i.id },
                    mitra = deliveries.firstOrNull { it.interestId == i.id }?.mitraId?.takeIf { it.isNotEmpty() }?.let(repo::profile),
                    gagalAntar = deliveries.firstOrNull { it.interestId == i.id && it.menungguAntarUlang }?.alasanGagal,
                    pengiriman = deliveries.firstOrNull { it.interestId == i.id }?.let { d ->
                        val mitra = d.mitraId.takeIf { it.isNotEmpty() }?.let(repo::profile)?.nama
                        if (mitra == null) "${d.kode} · mencari Mitra Logistik" else "${d.kode} · $mitra · ${d.status.label}"
                    },
                )
            }
        u.copy(focus = focusId?.let { f -> mine.firstOrNull { it.id == f } }, items = items, paying = u.paying?.let { selected -> items.firstOrNull { it.interest.id == selected.interest.id } })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IncomingUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> ui.update { it.copy(loading = value) } } }
    }

    fun askPayment(item: IncomingItem?) = ui.update { it.copy(paying = item) }
    fun confirmPayment() {
        val item = ui.value.paying ?: return
        process({ repo.confirmPayment(item.interest.id) }) { state, result ->
            state.copy(paying = null, message = (result as? ActionResult.Error)?.message ?: "Pembayaran diterima. Mitra boleh menjemput sesuai jadwal.")
        }
    }

    fun askAccept(item: IncomingItem?) = ui.update { it.copy(accepting = item) }
    fun askReject(item: IncomingItem?) = ui.update { it.copy(rejecting = item, rejectReason = "") }
    fun onRejectReason(v: String) = ui.update { it.copy(rejectReason = v) }
    fun askCancel(item: IncomingItem?) = ui.update {
        it.copy(cancelling = item, cancelReason = if (item?.interest?.mintaBatal != null) CancelReason.PEMBELI_BATAL else null, cancelNote = "")
    }
    fun onCancelReason(r: CancelReason) = ui.update { it.copy(cancelReason = r) }
    fun onCancelNote(v: String) = ui.update { it.copy(cancelNote = v) }
    fun consumeMessage() = ui.update { it.copy(message = null) }

    fun confirmAccept() {
        val item = ui.value.accepting ?: return
        process({ repo.acceptInterest(item.interest.id) }) { state, r ->
            state.copy(
                accepting = null,
                message = if (r is ActionResult.Error) r.message else "Tawaran diterima. Stok berkurang ${item.interest.jumlah} ${item.commodity.satuan}.",
            )
        }
    }

    fun confirmReject() {
        val item = ui.value.rejecting ?: return
        val reason = ui.value.rejectReason.ifBlank { "Ditolak penjual." }
        process({ repo.rejectInterest(item.interest.id, reason) }) { state, result ->
            state.copy(rejecting = null, message = (result as? ActionResult.Error)?.message ?: "Tawaran ${item.buyer?.namaTampil} ditolak.")
        }
    }

    fun confirmCancel() {
        val s = ui.value
        val item = s.cancelling ?: return
        val reason = s.cancelReason ?: return
        if (s.cancelNoteError != null) return
        val alasan = when (reason) {
            CancelReason.LAINNYA -> s.cancelNote.trim()
            CancelReason.PEMBELI_BATAL -> item.interest.mintaBatal ?: reason.title
            CancelReason.GAGAL_PANEN -> reason.title
        }
        process({ repo.cancelBySeller(item.interest.id, alasan, reason.stokKembali) }) { state, r ->
            state.copy(cancelling = null, message = if (r is ActionResult.Error) r.message else "Transaksi dibatalkan.")
        }
    }

    fun declineCancelRequest(item: IncomingItem) {
        process({ repo.declineCancelRequest(item.interest.id) }) { state, result ->
            state.copy(message = (result as? ActionResult.Error)?.message ?: "Permintaan batal ditolak. Transaksi tetap berjalan.")
        }
    }
    private fun process(action: suspend () -> ActionResult, finish: (IncomingUi, ActionResult) -> IncomingUi) {
        if (ui.value.saving) return
        ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = action()
            ui.update { finish(it, result).copy(saving = false) }
        }
    }
}

data class PriceListUi(
    val loading: Boolean = false,
    val prices: List<PriceSummary> = emptyList(),
    val error: String? = null,
)

class PriceListViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    val state: StateFlow<PriceListUi> = repo.hargaState.map { PriceListUi(it.loading, it.summaries, it.error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PriceListUi())
}
