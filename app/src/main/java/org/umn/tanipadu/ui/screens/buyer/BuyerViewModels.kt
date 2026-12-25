package org.umn.tanipadu.ui.screens.buyer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.umn.tanipadu.data.ActionResult
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.Commodity
import org.umn.tanipadu.data.Delivery
import org.umn.tanipadu.data.Interest
import org.umn.tanipadu.data.Offer
import org.umn.tanipadu.data.OrderStatus
import org.umn.tanipadu.data.OrderTab
import org.umn.tanipadu.data.PriceSummary
import org.umn.tanipadu.data.Profile
import org.umn.tanipadu.data.SampleData
import org.umn.tanipadu.data.TaniRepository
import org.umn.tanipadu.ui.components.FieldState
import org.umn.tanipadu.util.Validators

data class MarketItem(
    val offer: Offer,
    val commodity: Commodity,
    val seller: Profile?,
    val km: Int,
    val price: PriceSummary?,
    val perkiraan: Int?,
) {
    val adilPrice: Int? get() = price?.hargaHariIni
    val siapKirim: Boolean get() = offer.tanggalPanen == null || !offer.tanggalPanen.isAfter(SampleData.today)
}

private fun TaniRepository.marketItem(o: Offer, me: Profile?): MarketItem =
    MarketItem(o, commodity(o.komoditasId), sellerOf(o), me?.let { jarak(it, o) } ?: 0, priceSummary(o.komoditasId), perkiraanSaatPanen(o))

data class NearbySeller(val profile: Profile, val km: Int, val count: Int)

data class BuyerHomeUi(
    val loading: Boolean = true,
    val user: Profile? = null,
    val prices: List<PriceSummary> = emptyList(),
    val soon: List<MarketItem> = emptyList(),
    val nearby: List<NearbySeller> = emptyList(),
    val waiting: Int = 0,
)

class BuyerHomeViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val loading = MutableStateFlow(true)

    val state: StateFlow<BuyerHomeUi> = combine(loading, repo.currentUserId, repo.profiles, repo.offersWithPrices, repo.interests) { load, id, profiles, offers, interests ->
        val me = profiles.firstOrNull { it.id == id }
        val available = offers.filter { repo.offerAvailable(it) && it.penjualId != id }
        BuyerHomeUi(
            loading = load,
            user = me,
            prices = listOf("cabai", "bawang").mapNotNull(repo::priceSummary),
            soon = available.sortedWith(compareBy(nullsFirst()) { it.tanggalPanen }).take(3).map { repo.marketItem(it, me) },
            nearby = available.groupBy { it.penjualId }.mapNotNull { (pid, list) ->
                val p = profiles.firstOrNull { it.id == pid } ?: return@mapNotNull null
                NearbySeller(p, me?.let { repo.jarak(it, list.first()) } ?: 0, list.size)
            }.sortedBy { it.km }.take(2),
            waiting = interests.count { it.pembeliId == id && it.status == OrderStatus.MENUNGGU },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BuyerHomeUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> loading.value = value } }
    }
}

enum class HarvestKind(val label: String) { SEMUA("Semua"), SEKARANG("Panen Sekarang"), PRE_ORDER("Pre-Order") }
enum class SortBy(val label: String) { TERDEKAT("Terdekat"), PANEN("Panen tercepat"), HARGA("Adil Price terendah") }

data class MarketFilter(val maxJarak: Int? = null, val minStok: Int = 0, val komoditas: String? = null) {
    val activeCount: Int get() = listOfNotNull(maxJarak, komoditas).size + if (minStok > 0) 1 else 0
}

data class MarketUi(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val refreshError: String? = null,
    val query: String = "",
    val kind: HarvestKind = HarvestKind.SEMUA,
    val sort: SortBy = SortBy.TERDEKAT,
    val filter: MarketFilter = MarketFilter(),
    val draft: MarketFilter? = null,
    val seller: Profile? = null,
    val showSellerFilter: Boolean = true,
    val items: List<MarketItem> = emptyList(),
)

class MarketViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val sellerId = savedStateHandle.get<String>("seller")
    private val ui = MutableStateFlow(
        MarketUi(
            seller = sellerId?.let(repo::profile),
            filter = MarketFilter(komoditas = savedStateHandle.get<String>("komoditas")),
        ),
    )
    val commodities: List<Commodity> get() = repo.commodities

    val state: StateFlow<MarketUi> = combine(ui, repo.currentUserId, repo.offersWithPrices) { u, id, offers ->
        val me = id?.let(repo::profile)
        val seller = u.seller ?: if (u.showSellerFilter) {
            offers.firstOrNull { it.penjualId == sellerId }?.let(repo::sellerOf)
        } else null
        val q = u.query.trim().lowercase()
        val items = offers
            .asSequence()
            .filter { repo.offerAvailable(it) && it.penjualId != id }
            .map { repo.marketItem(it, me) }
            .filter { seller == null || it.offer.penjualId == seller.id }
            .filter { u.filter.komoditas == null || it.offer.komoditasId == u.filter.komoditas }
            .filter {
                when (u.kind) {
                    HarvestKind.SEMUA -> true
                    HarvestKind.SEKARANG -> it.siapKirim
                    HarvestKind.PRE_ORDER -> !it.siapKirim
                }
            }
            .filter { q.isEmpty() || listOf(it.offer.judul, it.commodity.nama, it.seller?.namaTampil.orEmpty(), it.seller?.desa.orEmpty()).any { s -> s.lowercase().contains(q) } }
            .filter { u.filter.maxJarak == null || it.km <= u.filter.maxJarak }
            .filter { it.offer.stokTersedia >= u.filter.minStok }
            .toList()
            .let { list ->
                when (u.sort) {
                    SortBy.TERDEKAT -> list.sortedBy { it.km }
                    SortBy.PANEN -> list.sortedWith(compareBy(nullsFirst()) { it.offer.tanggalPanen })
                    SortBy.HARGA -> list.sortedWith(compareBy(nullsLast()) { it.adilPrice })
                }
            }
        u.copy(items = items, seller = seller)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MarketUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> ui.update { it.copy(loading = value) } } }
    }

    fun onQuery(v: String) = ui.update { it.copy(query = v) }
    fun onKind(k: HarvestKind) = ui.update { it.copy(kind = k) }
    fun cycleSort() = ui.update { it.copy(sort = SortBy.entries[(it.sort.ordinal + 1) % SortBy.entries.size]) }
    fun clearSeller() = ui.update { it.copy(seller = null, showSellerFilter = false) }

    fun openFilter() = ui.update { it.copy(draft = it.filter) }
    fun editDraft(block: (MarketFilter) -> MarketFilter) = ui.update { it.copy(draft = it.draft?.let(block)) }
    fun applyFilter() = ui.update { it.copy(filter = it.draft ?: it.filter, draft = null) }
    fun dismissFilter() = ui.update { it.copy(draft = null) }
    fun resetDraft() = ui.update { it.copy(draft = MarketFilter()) }

    fun clearRefreshError() = ui.update { it.copy(refreshError = null) }

    fun refresh() {
        viewModelScope.launch {
            ui.update { it.copy(refreshing = true, refreshError = null) }
            val refreshed = repo.refreshMarket()
            ui.update { it.copy(refreshing = false, refreshError = if (refreshed) null else "Pasar belum bisa disegarkan. Menampilkan data yang tersimpan.") }
        }
    }
}

data class OfferDetailUi(
    val loading: Boolean = true,
    val item: MarketItem? = null,
    val others: List<MarketItem> = emptyList(),
    val existing: Interest? = null,
    val verified: Boolean = true,
    val available: Boolean = true,
)

class OfferDetailViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val offerId: String = checkNotNull(savedStateHandle["offerId"])
    private val loading = MutableStateFlow(true)

    val state: StateFlow<OfferDetailUi> = combine(loading, repo.currentUserId, repo.offersWithPrices, repo.interests) { load, id, offers, interests ->
        val me = id?.let(repo::profile)
        val liveOffer = offers.firstOrNull { it.id == offerId }
        val offer = liveOffer ?: repo.orderOffer(offerId)?.takeIf {
            id == it.penjualId || interests.any { order -> order.offerId == offerId && order.pembeliId == id }
        }
        OfferDetailUi(
            loading = load,
            item = offer?.let { repo.marketItem(it, me) },
            others = offers.filter { offer != null && it.penjualId == offer.penjualId && it.id != offer.id && repo.offerAvailable(it) }.map { repo.marketItem(it, me) },
            existing = interests.firstOrNull { it.offerId == offerId && it.pembeliId == id && it.status in setOf(OrderStatus.MENUNGGU, OrderStatus.DITERIMA, OrderStatus.DIKIRIM) },
            verified = me?.terverifikasi == true,
            available = liveOffer?.let(repo::offerAvailable) == true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OfferDetailUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> loading.value = value } }
    }

}

data class SubmitInterestUi(
    val item: MarketItem? = null,
    val jumlah: FieldState = FieldState(),
    val harga: FieldState = FieldState(),
    val tanggal: LocalDate = SampleData.today,
    val minTanggal: LocalDate = SampleData.today,
    val catatan: FieldState = FieldState(),
    val showDatePicker: Boolean = false,
    val stokBerubah: String? = null,
    val sending: Boolean = false,
    val sentId: String? = null,
    val verified: Boolean = true,
    val available: Boolean = true,
) {
    val stok: Int get() = item?.offer?.stokTersedia ?: 0
    val satuan: String get() = item?.commodity?.satuan.orEmpty()
    val jumlahError: String? get() = Validators.wholeNumber(jumlah.value, "Jumlah", min = 1, max = stok, unit = satuan)
        ?.let { if (it.contains("maksimal")) "Melebihi stok tersedia ($stok $satuan)" else it }
    val hargaError: String? get() = Validators.wholeNumber(harga.value, "Harga tawar", min = 100, max = 10_000_000)
    val tanggalError: String? get() = if (tanggal.isBefore(minTanggal)) "Tanggal butuh tidak boleh sebelum tanggal panen" else null
    val catatanError: String? get() = Validators.maxLength(catatan.value, "Catatan", 200)
    val totalBarang: Long get() = (jumlah.value.toIntOrNull() ?: 0).toLong() * (harga.value.toIntOrNull() ?: 0)
    val ongkir: Int get() = (item?.km ?: 0) * SampleData.TARIF_PER_KM
    val total: Long get() = totalBarang + ongkir
    val canSubmit: Boolean
        get() = item != null && verified && available && jumlahError == null && hargaError == null && tanggalError == null && catatanError == null && !sending
}

class SubmitInterestViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val offerId: String = checkNotNull(savedStateHandle["offerId"])
    private val _state = MutableStateFlow(initial())
    val state: StateFlow<SubmitInterestUi> = _state.asStateFlow()

    private fun initial(): SubmitInterestUi {
        val me = repo.currentUser()
        val offer = repo.offer(offerId) ?: return SubmitInterestUi()
        val item = repo.marketItem(offer, me)
        val min = offer.tanggalPanen?.takeIf { it.isAfter(SampleData.today) } ?: SampleData.today
        return SubmitInterestUi(
            item = item,
            harga = FieldState(item.adilPrice?.toString().orEmpty()),
            tanggal = min,
            minTanggal = min,
            verified = me?.terverifikasi == true,
            available = repo.offerAvailable(offer),
        )
    }

    init {
        viewModelScope.launch {
            combine(repo.offersWithPrices, repo.profiles, repo.currentUserId) { offers, profiles, userId ->
                val user = profiles.firstOrNull { it.id == userId }
                val offer = offers.firstOrNull { it.id == offerId }
                user to offer
            }.collect { (user, offer) ->
                _state.update { ui ->
                    if (offer == null) {
                        ui.copy(available = false)
                    } else {
                        val item = repo.marketItem(offer, user)
                        val min = offer.tanggalPanen?.takeIf { it.isAfter(SampleData.today) } ?: SampleData.today
                        ui.copy(
                            item = item,
                            minTanggal = min,
                            tanggal = if (ui.item == null) min else ui.tanggal,
                            verified = user?.terverifikasi == true,
                            available = repo.offerAvailable(offer),
                            harga = if (!ui.harga.touched) ui.harga.copy(value = item.adilPrice?.toString().orEmpty()) else ui.harga,
                        )
                    }
                }
            }
        }
    }

    fun onJumlah(v: String) = _state.update { it.copy(jumlah = it.jumlah.copy(value = v, touched = true), stokBerubah = null) }
    fun onHarga(v: String) = _state.update { it.copy(harga = it.harga.copy(value = v.replace(".", ""), touched = true)) }
    fun touchHarga() = _state.update { it.copy(harga = it.harga.copy(touched = true)) }
    fun onCatatan(v: String) = _state.update { it.copy(catatan = it.catatan.copy(value = v)) }
    fun onTanggal(d: LocalDate) = _state.update { it.copy(tanggal = d) }
    fun showDatePicker(show: Boolean) = _state.update { it.copy(showDatePicker = show) }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        viewModelScope.launch {
            _state.update { it.copy(sending = true) }

            val result = repo.submitInterest(offerId, s.jumlah.value.toInt(), s.harga.value.toInt(), s.tanggal, s.catatan.value)
            result.onSuccess { interest -> _state.update { it.copy(sending = false, sentId = interest.id) } }
            result.onFailure { e ->
                val offer = repo.offer(offerId)
                _state.update {
                    it.copy(
                        sending = false,
                        stokBerubah = e.message,
                        item = offer?.let { o -> repo.marketItem(o, repo.currentUser()) } ?: it.item,
                        jumlah = it.jumlah.copy(touched = true),
                    )
                }
            }
        }
    }

    fun onNavigated() = _state.update { it.copy(sentId = null) }
}

data class OrderItem(
    val interest: Interest,
    val offer: Offer,
    val commodity: Commodity,
    val seller: Profile?,
    val delivery: Delivery?,
    val mitra: Profile? = null,
)

enum class CancelRequestReason(val title: String, val subtitle: String) {
    KEBUTUHAN_BATAL("Kebutuhan batal", "Misalnya acara atau pesanan katering batal."),
    SALAH_JUMLAH("Salah jumlah atau tanggal", "Pengajuan perlu dibuat ulang dengan data yang benar."),
    LAINNYA("Alasan lain", "Tulis alasannya untuk penjual."),
}

data class MyOrdersUi(
    val loading: Boolean = true,
    val tab: OrderTab = OrderTab.SEMUA,
    val items: List<OrderItem> = emptyList(),
    val counts: Map<OrderTab, Int> = emptyMap(),
    val cancelling: OrderItem? = null,
    val saving: Boolean = false,
    val detail: OrderItem? = null,
    val requesting: OrderItem? = null,
    val requestReason: CancelRequestReason? = null,
    val requestNote: String = "",
    val message: String? = null,
    val reviewing: OrderItem? = null,
    val bintangPenjual: Int = 0,
    val bintangMitra: Int = 0,
    val komentar: String = "",
) {
    val requestNoteError: String? get() = if (requestReason == CancelRequestReason.LAINNYA && requestNote.isBlank()) "Tulis alasan pembatalan" else null
    val butuhBintangMitra: Boolean get() = reviewing?.mitra != null
    val komentarError: String? get() = if (komentar.length > 500) "Maksimal 500 karakter" else null
    val bisaKirimUlasan: Boolean get() = bintangPenjual in 1..5 && (!butuhBintangMitra || bintangMitra in 1..5) && komentarError == null
}

class MyOrdersViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val ui = MutableStateFlow(MyOrdersUi())

    val state: StateFlow<MyOrdersUi> = combine(ui, repo.currentUserId, repo.offersWithPrices, repo.interests, repo.deliveries) { u, id, offers, interests, deliveries ->
        val mine = interests.filter { it.pembeliId == id }.mapNotNull { i ->
            val o = offers.firstOrNull { it.id == i.offerId } ?: repo.orderOffer(i.offerId) ?: return@mapNotNull null
            OrderItem(i, o, repo.commodity(o.komoditasId), repo.sellerOf(o), deliveries.firstOrNull { it.interestId == i.id }, deliveries.firstOrNull { it.interestId == i.id }?.mitraId?.takeIf { it.isNotEmpty() }?.let(repo::profile))
        }
        u.copy(
            items = mine.filter { it.interest.status in u.tab.statuses }.sortedBy {
                when (it.interest.status) {
                    OrderStatus.DITERIMA -> 0
                    OrderStatus.DIKIRIM -> 1
                    OrderStatus.MENUNGGU -> 2
                    OrderStatus.SELESAI -> 3
                    OrderStatus.DITOLAK, OrderStatus.DIBATALKAN -> 4
                }
            },
            detail = u.detail?.let { selected -> mine.firstOrNull { it.interest.id == selected.interest.id } },
            counts = OrderTab.entries.associateWith { t -> mine.count { it.interest.status in t.statuses } },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyOrdersUi())

    init {
        viewModelScope.launch { repo.initialLoading.collect { value -> ui.update { it.copy(loading = value) } } }
    }

    fun setTab(t: OrderTab) = ui.update { it.copy(tab = t) }
    fun askCancel(item: OrderItem?) = ui.update { it.copy(cancelling = item) }
    fun showDetail(item: OrderItem?) = ui.update { it.copy(detail = item) }
    fun askRequest(item: OrderItem?) = ui.update { it.copy(requesting = item, requestReason = null, requestNote = "") }
    fun onRequestReason(r: CancelRequestReason) = ui.update { it.copy(requestReason = r) }
    fun onRequestNote(v: String) = ui.update { it.copy(requestNote = v) }
    fun consumeMessage() = ui.update { it.copy(message = null) }
    fun askReview(item: OrderItem?) = ui.update { it.copy(reviewing = item, bintangPenjual = 0, bintangMitra = 0, komentar = "", detail = null) }
    fun onBintangPenjual(v: Int) = ui.update { it.copy(bintangPenjual = v) }
    fun onBintangMitra(v: Int) = ui.update { it.copy(bintangMitra = v) }
    fun onKomentar(v: String) = ui.update { it.copy(komentar = v) }

    fun confirmReview() {
        val s = ui.value
        val item = s.reviewing ?: return
        if (!s.bisaKirimUlasan) return
        process({ repo.reviewOrder(item.interest.id, s.bintangPenjual, s.bintangMitra.takeIf { s.butuhBintangMitra }, s.komentar) }) { state, result ->
            if (result is ActionResult.Error) state.copy(message = result.message)
            else state.copy(reviewing = null, message = "Terima kasih. Ulasanmu membantu pembeli lain.")
        }
    }

    fun confirmCancel() {
        val item = ui.value.cancelling ?: return
        process({ repo.cancelInterest(item.interest.id) }) { state, result ->
            state.copy(cancelling = null, message = (result as? ActionResult.Error)?.message ?: "Pengajuan ${item.commodity.nama} dibatalkan.")
        }
    }

    fun confirmRequest() {
        val s = ui.value
        val item = s.requesting ?: return
        val reason = s.requestReason ?: return
        if (s.requestNoteError != null) return
        val note = if (reason == CancelRequestReason.LAINNYA) s.requestNote.trim() else reason.title
        process({ repo.requestCancel(item.interest.id, note) }) { state, result ->
            state.copy(requesting = null, message = (result as? ActionResult.Error)?.message ?: "Permintaan batal disimpan. Penjual yang memutuskan.")
        }
    }

    private fun process(action: suspend () -> ActionResult, finish: (MyOrdersUi, ActionResult) -> MyOrdersUi) {
        if (ui.value.saving) return
        ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = action()
            ui.update { finish(it, result).copy(saving = false) }
        }
    }
}

data class PriceInfoUi(
    val loading: Boolean = false,
    val error: String? = null,
    val selected: String = "cabai",
    val horizon: Int = 7,
    val summary: PriceSummary? = null,
    val all: List<PriceSummary> = emptyList(),
)

class PriceInfoViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val ui = MutableStateFlow(PriceInfoUi())
    val state: StateFlow<PriceInfoUi> = combine(ui, repo.hargaState) { u, feed ->
        u.copy(loading = feed.loading, error = feed.error, summary = feed.summaries.firstOrNull { it.commodity.id == u.selected }, all = feed.summaries)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PriceInfoUi())

    fun select(id: String) = ui.update { it.copy(selected = id) }
    fun setHorizon(h: Int) = ui.update { it.copy(horizon = h) }
}

data class InterestSentUi(
    val loading: Boolean = true,
    val interest: Interest? = null,
    val offer: Offer? = null,
    val commodity: Commodity? = null,
    val seller: Profile? = null,
)

class InterestSentViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val interestId: String? = savedStateHandle["interestId"]
    val state = combine(repo.interests, repo.offersWithPrices, repo.initialLoading) { orders, offers, loading ->
        val order = orders.firstOrNull { it.id == interestId }
        val offer = order?.let { order -> offers.firstOrNull { it.id == order.offerId } ?: repo.orderOffer(order.offerId) }
        InterestSentUi(loading, order, offer, offer?.let { repo.commodity(it.komoditasId) }, offer?.let(repo::sellerOf))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InterestSentUi())
}
