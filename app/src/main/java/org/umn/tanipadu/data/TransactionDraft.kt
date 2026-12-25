package org.umn.tanipadu.data

import java.time.LocalDate
import org.umn.tanipadu.data.remote.newId
import org.umn.tanipadu.util.Validators
import org.umn.tanipadu.util.rupiah
import org.umn.tanipadu.util.sedang

internal class TransactionDraft(
    private val userId: String,
    state: RoomState,
    private val remoteMode: Boolean,
    private val commodity: (String) -> Commodity,
    private val jarak: (Profile, Offer) -> Int,
) {
    var profiles = state.profiles
    var offers = state.offers
    var interests = state.interests
    var deliveries = state.deliveries
    var activities = state.activities
    val removedOffers = mutableListOf<Offer>()
    val stockFromOrder = mutableSetOf<String>()
    val failedHarvest = mutableSetOf<String>()
    val autoRejected = mutableSetOf<String>()

    private val archivedOffers = state.archivedOffers
    private val activeOrderStatuses = setOf(OrderStatus.MENUNGGU, OrderStatus.DITERIMA, OrderStatus.DIKIRIM)

    private fun profile(id: String) = profiles.firstOrNull { it.id == id }
    private fun currentUser() = profile(userId)
    private fun offer(id: String) = offers.firstOrNull { it.id == id }
    private fun orderOffer(id: String) = offer(id) ?: archivedOffers[id]
    private fun interest(id: String) = interests.firstOrNull { it.id == id }
    private fun sellerOf(offer: Offer) = profile(offer.penjualId) ?: offer.sellerSummary()

    private fun log(jenis: ActivityType, judul: String, detail: String) {
        activities = listOf(ActivityLog(newId(), jenis, judul, detail, "Hari ini")) + activities
    }

    private fun updateProfile(id: String, transform: (Profile) -> Profile) {
        profiles = profiles.map { if (it.id == id) transform(it) else it }
    }

    private fun updateInterest(id: String, transform: (Interest) -> Interest) {
        interests = interests.map { if (it.id == id) transform(it) else it }
    }

    fun chooseRole(role: Role): ActionResult {
        val me = currentUser() ?: return ActionResult.Error("Silakan masuk lagi.")
        if (role == Role.ADMIN || me.peran != null) return ActionResult.Error("Peran akun sudah ditentukan.")
        updateProfile(userId) { it.copy(peran = role) }
        return ActionResult.Ok
    }

    private fun changeOffer(before: Offer?, after: Offer?): ActionResult {
        when {
            before == null -> offers = listOf(checkNotNull(after)) + offers
            after == null -> {
                offers = offers.filterNot { it.id == before.id }
                removedOffers += before
            }
            else -> offers = offers.map { if (it.id == before.id) after else it }
        }
        return ActionResult.Ok
    }

    private fun changeStock(before: Offer, after: Offer, applyTransaction: () -> Unit): ActionResult {
        stockFromOrder += before.id
        if (after.jumlahAwal < before.jumlahAwal) failedHarvest += before.id
        changeOffer(before, after)
        applyTransaction()
        return ActionResult.Ok
    }

    fun saveProfile(
        namaUsaha: String, noWa: String, desa: String, lat: Double, lng: Double, dokumen: List<String>,
        fotoProfil: String? = currentUser()?.fotoProfil, alamat: String = currentUser()?.alamat.orEmpty(),
        gpsLat: Double? = null, gpsLng: Double? = null,
    ): ActionResult = run action@ {
        val id = userId ?: return@action ActionResult.Error("Sesi berakhir. Silakan masuk lagi.")
        val digits = noWa.filter(Char::isDigit)
        val normalized = if (digits.startsWith("0")) "62" + digits.drop(1) else digits
        updateProfile(id) {
            it.copy(
                namaUsaha = namaUsaha.trim(),
                noWa = normalized,
                desa = desa,
                alamat = alamat.trim(),
                lat = lat,
                lng = lng,
                gpsLat = gpsLat,
                gpsLng = gpsLng,
                dokumen = dokumen.ifEmpty { it.dokumen },
                fotoProfil = fotoProfil,
                verifikasi = if (it.verifikasi == VerificationStatus.BELUM_LENGKAP || it.verifikasi == VerificationStatus.DITOLAK) {
                    VerificationStatus.MENUNGGU
                } else {
                    it.verifikasi
                },
            )
        }
        offers.filter { it.penjualId == id }.forEach { offer ->
            val updated = offer.copy(lat = lat, lng = lng, namaPenjual = namaUsaha.trim(), desaPenjual = desa)
            changeOffer(offer, updated)
        }
        ActionResult.Ok
    }

    private fun approveUser(id: String) {
        updateProfile(id) { it.copy(verifikasi = VerificationStatus.DISETUJUI) }
        profile(id)?.let { log(ActivityType.AKUN, "Akun disetujui", "${it.namaTampil} · ${it.peran?.label}") }
    }

    private fun rejectUser(id: String) {
        updateProfile(id) { it.copy(verifikasi = VerificationStatus.DITOLAK) }
        profile(id)?.let { log(ActivityType.AKUN, "Dokumen ditolak", "${it.namaTampil} · diminta unggah ulang") }
    }

    fun createOffer(komoditasId: String, judul: String, jumlah: Int, tanggalPanen: LocalDate, deskripsi: String, fotoUri: String?): ActionResult = run action@ {
        val me = currentUser() ?: return@action ActionResult.Error("Sesi berakhir. Silakan masuk lagi.")
        if (me.peran != Role.PENJUAL || !me.terverifikasi) return@action ActionResult.Error("Akunmu masih menunggu verifikasi admin.")
        val c = commodity(komoditasId)
        val offer = Offer(
            id = newId(),
            penjualId = me.id,
            komoditasId = komoditasId,
            judul = judul.trim().ifBlank { c.nama },
            deskripsi = deskripsi.trim().ifBlank { "${c.nama} hasil panen ${me.namaTampil}." },
            jumlahAwal = jumlah,
            stokTersedia = jumlah,
            tanggalPanen = tanggalPanen,
            lat = me.lat,
            lng = me.lng,
            fotoUri = fotoUri,
            namaPenjual = me.namaTampil,
            desaPenjual = me.desa,
        )
        changeOffer(null, offer)
    }

    fun editOffer(id: String, judul: String, jumlah: Int, tanggalPanen: LocalDate?, deskripsi: String, fotoUri: String?, foto: Int?, expectedVersion: String): ActionResult = run action@ {
        val offer = offer(id) ?: return@action ActionResult.Error("Penawaran tidak ditemukan.")
        if (currentUser()?.id != offer.penjualId) return@action ActionResult.Error("Penjualan ini bukan milikmu.")
        if (offer.versi != expectedVersion) return@action ActionResult.Error("Penawaran sudah berubah. Buka ulang Ubah Penjualan untuk melihat data terbaru.")
        if (jumlah < offer.terjual) {
            return@action ActionResult.Error("Jumlah tidak boleh kurang dari yang sudah terjual (${offer.terjual}).")
        }
        val stok = jumlah - offer.terjual
        changeOffer(offer, offer.copy(
                judul = judul.trim().ifBlank { offer.judul },
                deskripsi = deskripsi.trim().ifBlank { offer.deskripsi },
                jumlahAwal = jumlah,
                stokTersedia = stok,
                tanggalPanen = tanggalPanen,
                foto = foto,
                fotoUri = fotoUri,
                status = when {
                    offer.status == OfferStatus.DITUTUP -> OfferStatus.DITUTUP
                    stok == 0 -> OfferStatus.HABIS
                    else -> OfferStatus.AKTIF
                },
        ))
    }

    fun setOfferClosed(id: String, closed: Boolean): ActionResult = run action@ {
        val offer = offer(id) ?: return@action ActionResult.Error("Penawaran tidak ditemukan.")
        if (currentUser()?.id != offer.penjualId) return@action ActionResult.Error("Penjualan ini bukan milikmu.")
        changeOffer(offer, offer.copy(status = if (closed) OfferStatus.DITUTUP else if (offer.stokTersedia == 0) OfferStatus.HABIS else OfferStatus.AKTIF))
    }

    fun deleteOfferReason(id: String): String? = when {
        interests.any { it.offerId == id && it.status in activeOrderStatuses } ->
            "Penjualan masih punya pesanan Menunggu, Diterima, atau Dikirim."
        else -> null
    }

    fun deleteOffer(id: String): ActionResult = run action@ {
        val offer = offer(id) ?: return@action ActionResult.Error("Penawaran tidak ditemukan.")
        if (currentUser()?.id != offer.penjualId) return@action ActionResult.Error("Penjualan ini bukan milikmu.")
        deleteOfferReason(id)?.let { return@action ActionResult.Error(it) }
        changeOffer(offer, null)
    }

    fun acceptInterest(interestId: String): ActionResult = run action@ {
        val interest = interest(interestId) ?: return@action ActionResult.Error("Tawaran tidak ditemukan.")
        val offer = offer(interest.offerId) ?: return@action ActionResult.Error("Penawaran tidak ditemukan.")
        if (currentUser()?.peran != Role.PENJUAL || offer.penjualId != userId) return@action ActionResult.Error("Hanya penjual pemilik yang bisa menerima tawaran.")
        if (!offer.bisaDipesan) return@action ActionResult.Error("Penawaran sudah ditutup atau stok habis.")
        if (interest.status != OrderStatus.MENUNGGU) return@action ActionResult.Error("Tawaran ini sudah dijawab.")
        if (interest.jumlah > offer.stokTersedia) {
            return@action ActionResult.Error("Jumlah ${interest.jumlah} melebihi stok tersedia ${offer.stokTersedia}.")
        }
        val sisa = offer.stokTersedia - interest.jumlah
        changeStock(offer, offer.copy(stokTersedia = sisa, status = if (sisa == 0) OfferStatus.HABIS else offer.status)) {
            interests = interests.let { list ->
                list.map {
                    when {
                        it.id == interestId -> it.copy(status = OrderStatus.DITERIMA, dibayar = false)
                        sisa == 0 && it.offerId == offer.id && it.status == OrderStatus.MENUNGGU -> {
                            autoRejected += it.id
                            it.copy(status = OrderStatus.DITOLAK, alasan = "Stok sudah habis.")
                        }
                        else -> it
                    }
                }
            }
            val buyer = profile(interest.pembeliId)
            val seller = sellerOf(offer)
            val c = commodity(offer.komoditasId)
            val deliveryId = newId()
            val kode = "D-" + deliveryId.take(6).uppercase()
            val mitra = profiles.firstOrNull {
                it.peran == Role.LOGISTIK && it.terverifikasi && !it.diblokir && it.mitraSiap
            }?.id.orEmpty()
            deliveries = deliveries.let {
                listOf(
                    Delivery(
                        id = deliveryId,
                        kode = kode,
                        interestId = interestId,
                        mitraId = mitra,
                        komoditasId = c.id,
                        jumlah = "${interest.jumlah} ${c.satuan}",
                        dari = seller?.desa?.substringAfterLast(", ") ?: "-",
                        ke = buyer?.desa?.substringAfterLast(", ") ?: "-",
                        penjual = seller?.namaTampil ?: "-",
                        pembeli = buyer?.namaTampil ?: "-",
                        eta = if (mitra.isEmpty()) "Mencari mitra" else "Menunggu jadwal",
                        ongkir = interest.ongkir,
                        status = DeliveryStatus.MENUNGGU_DIJEMPUT,
                        tanggalJemput = maxOf(offer.tanggalPanen ?: SampleData.today, SampleData.today),
                        tanggalDiterima = SampleData.today,
                    ),
                ) + it
            }
            log(ActivityType.TRANSAKSI, "${seller?.namaTampil} menerima tawaran", "${offer.judul} · ${interest.jumlah} ${c.satuan} · ${buyer?.namaTampil}")
        }
    }

    fun rejectInterest(interestId: String, alasan: String): ActionResult {
        val inquiry = interest(interestId) ?: return ActionResult.Error("Tawaran tidak ditemukan.")
        val sellerId = orderOffer(inquiry.offerId)?.penjualId
        if (sellerId == null || currentUser()?.id != sellerId) return ActionResult.Error("Tawaran ini bukan untuk penjualanmu.")
        if (inquiry.status != OrderStatus.MENUNGGU) return ActionResult.Error("Tawaran ini sudah dijawab.")
        updateInterest(interestId) { it.copy(status = OrderStatus.DITOLAK, alasan = alasan) }
        return ActionResult.Ok
    }

    fun confirmPayment(interestId: String): ActionResult {
        val i = interest(interestId) ?: return ActionResult.Error("Transaksi tidak ditemukan.")
        val o = orderOffer(i.offerId) ?: return ActionResult.Error("Penawaran tidak ditemukan.")
        if (currentUser()?.peran != Role.PENJUAL || o.penjualId != userId) return ActionResult.Error("Hanya penjual pemilik yang bisa mengonfirmasi pembayaran.")
        if (i.status != OrderStatus.DITERIMA) return ActionResult.Error("Pembayaran hanya bisa dikonfirmasi untuk pesanan diterima.")
        if (i.dibayar) return ActionResult.Error("Pembayaran sudah dikonfirmasi.")
        if (i.mintaBatal != null) return ActionResult.Error("Putuskan permintaan batal lebih dulu.")
        updateInterest(interestId) { it.copy(dibayar = true) }
        log(ActivityType.TRANSAKSI, "Pembayaran diterima penjual", "${o.judul} · ${i.totalBarang.rupiah()} · ${profile(i.pembeliId)?.namaTampil}")
        return ActionResult.Ok
    }

    private fun cancelDelivery(interestId: String, alasan: String) {
        deliveries = deliveries.let { list -> list.map {
            if (it.interestId == interestId && it.status != DeliveryStatus.TERKIRIM) it.copy(status = DeliveryStatus.DIBATALKAN, alasanBatal = if (it.status == DeliveryStatus.DALAM_PERJALANAN) "$alasan. Antar kembali barang ke penjual." else alasan, menungguAntarUlang = false, eta = "Dibatalkan") else it
        } }
    }

    fun reportKendala(interestId: String, alasan: String, catatan: String, fotoUri: String?): ActionResult {
        val me = currentUser() ?: return ActionResult.Error("Silakan masuk lagi.")
        val role = me.peran ?: return ActionResult.Error("Pilih peran lebih dulu.")
        val i = interest(interestId) ?: return ActionResult.Error("Transaksi tidak ditemukan.")
        val o = orderOffer(i.offerId) ?: return ActionResult.Error("Penawaran tidak ditemukan.")
        if (!((me.peran == Role.PEMBELI && i.pembeliId == me.id) || (me.peran == Role.PENJUAL && o.penjualId == me.id))) return ActionResult.Error("Hanya pembeli atau penjual pesanan ini yang bisa melapor.")
        if (!i.bisaLaporKendala) return ActionResult.Error("Laporan hanya untuk pesanan dikirim atau selesai tanpa kendala terbuka.")
        Validators.kendalaReason(alasan)?.let { return ActionResult.Error(it) }
        Validators.kendalaNote(alasan, catatan)?.let { return ActionResult.Error(it) }
        Validators.kendalaPhoto(alasan, fotoUri != null)?.let { return ActionResult.Error(it) }
        updateInterest(interestId) { it.copy(kendala = Kendala(alasan, catatan.trim(), role, fotoUri != null, KendalaStatus.DILAPORKAN, fotoUri = fotoUri, id = newId())) }
        log(ActivityType.KENDALA, "Kendala dilaporkan ${me.peran?.label?.lowercase()}", listOf(o.judul, me.namaTampil, alasan, catatan.trim()).filter { it.isNotBlank() }.joinToString(" · "))
        return ActionResult.Ok
    }

    fun resolveKendala(interestId: String, batalkan: Boolean): ActionResult = run action@ {
        if (currentUser()?.peran != Role.ADMIN) return@action ActionResult.Error("Hanya admin yang bisa menangani kendala.")
        val i = interest(interestId) ?: return@action ActionResult.Error("Transaksi tidak ditemukan.")
        val k = i.kendala ?: return@action ActionResult.Error("Kendala tidak ditemukan.")
        if (!i.kendalaTerbuka) return@action ActionResult.Error("Kendala ini sudah ditangani.")
        val keputusan = if (batalkan) "Batalkan transaksi" else "Lanjutkan pesanan"
        val alasan = k.alasan + k.catatan.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
        val penyelesaian: () -> Unit = {
            if (batalkan) {
                cancelDelivery(i.id, alasan)
                log(ActivityType.PEMBATALAN, "Transaksi dibatalkan admin", listOfNotNull(orderOffer(i.offerId)?.judul, k.alasan, k.catatan).filter { it.isNotBlank() }.joinToString(" · "))
            }
            updateInterest(i.id) { it.copy(
                status = if (batalkan) OrderStatus.DIBATALKAN else it.status,
                alasan = if (batalkan) alasan else it.alasan,
                mintaBatal = if (batalkan) null else it.mintaBatal,
                kendala = k.copy(status = KendalaStatus.SELESAI, keputusan = keputusan),
            ) }
            log(ActivityType.KENDALA, "Kendala ditangani admin", "${orderOffer(i.offerId)?.judul} · $keputusan · ${k.alasan}")
        }
        val sudahDijemput = i.status in setOf(OrderStatus.DIKIRIM, OrderStatus.SELESAI) || deliveries.any {
            it.interestId == i.id && (it.tanggalDijemput != null || it.waktuJemput.isNotBlank() || it.status in setOf(DeliveryStatus.DALAM_PERJALANAN, DeliveryStatus.TERKIRIM))
        }
        val offer = offer(i.offerId)
        if (batalkan && !sudahDijemput && i.status == OrderStatus.DITERIMA && offer != null) {
            if (offer.terjual < i.jumlah) return@action ActionResult.Error("Stok penjualan sudah berubah. Segarkan data sebelum membatalkan.")
            changeStock(offer, withRestoredStock(offer, i.jumlah), penyelesaian)
        } else {
            penyelesaian()
            ActionResult.Ok
        }
    }

    private fun withRestoredStock(offer: Offer, jumlah: Int): Offer = offer.copy(
        stokTersedia = offer.stokTersedia + jumlah,
        status = if (offer.status == OfferStatus.HABIS) OfferStatus.AKTIF else offer.status,
    )

    fun cancelBySeller(interestId: String, alasan: String, stokKembali: Boolean): ActionResult = run action@ {
        val interest = interest(interestId) ?: return@action ActionResult.Error("Transaksi tidak ditemukan.")
        if (currentUser()?.peran != Role.PENJUAL || orderOffer(interest.offerId)?.penjualId != userId) {
            return@action ActionResult.Error("Hanya penjual pemilik yang bisa membatalkan transaksi.")
        }
        if (interest.status != OrderStatus.DITERIMA) return@action ActionResult.Error("Transaksi ini tidak bisa dibatalkan lagi.")
        if (deliveries.any { it.interestId == interestId && it.status != DeliveryStatus.MENUNGGU_DIJEMPUT }) {
            return@action ActionResult.Error("Barang sudah dijemput mitra, transaksi tidak bisa dibatalkan.")
        }
        val cancel: () -> Unit = {
            updateInterest(interestId) { it.copy(status = OrderStatus.DIBATALKAN, alasan = alasan, mintaBatal = null) }
            cancelDelivery(interestId, alasan)
            log(ActivityType.PEMBATALAN, "Transaksi dibatalkan penjual", alasan)
        }
        val offer = offer(interest.offerId)
        if (offer == null) {
            cancel()
            return@action ActionResult.Ok
        }
        if (offer.terjual < interest.jumlah) return@action ActionResult.Error("Stok penjualan sudah berubah. Segarkan data sebelum membatalkan.")
        val updated = if (stokKembali) withRestoredStock(offer, interest.jumlah) else offer.copy(jumlahAwal = offer.jumlahAwal - interest.jumlah)
        changeStock(offer, updated, cancel)
    }

    fun declineCancelRequest(interestId: String): ActionResult {
        val i = interest(interestId) ?: return ActionResult.Error("Tawaran tidak ditemukan.")
        if (currentUser()?.peran != Role.PENJUAL || orderOffer(i.offerId)?.penjualId != userId || i.status != OrderStatus.DITERIMA || i.mintaBatal == null) {
            return ActionResult.Error("Permintaan pembatalan sudah tidak tersedia.")
        }
        updateInterest(interestId) { it.copy(mintaBatal = null, batalDitolak = true) }
        return ActionResult.Ok
    }

    fun submitInterest(offerId: String, jumlah: Int, hargaTawar: Int, tanggalButuh: LocalDate, catatan: String): Result<Interest> {
        val me = currentUser() ?: return Result.failure(IllegalStateException("Sesi berakhir. Silakan masuk lagi."))
        if (me.peran != Role.PEMBELI || offer(offerId)?.penjualId == me.id) {
            return Result.failure(IllegalStateException("Hanya pembeli yang dapat mengajukan minat."))
        }
        if (!me.terverifikasi) return Result.failure(IllegalStateException("Akunmu masih menunggu verifikasi admin."))
        val offer = offer(offerId) ?: return Result.failure(IllegalStateException("Penawaran tidak ditemukan."))
        if (!offerAvailable(offer)) return Result.failure(IllegalStateException("Penawaran ini sudah tidak menerima pesanan."))
        if (offer.tanggalPanen?.let { tanggalButuh.isBefore(it) } == true) {
            return Result.failure(IllegalStateException("Tanggal panen berubah. Pilih tanggal butuh setelah panen."))
        }
        if (jumlah <= 0 || hargaTawar <= 0) return Result.failure(IllegalStateException("Jumlah dan harga harus lebih dari nol."))
        if (jumlah > offer.stokTersedia) {
            return Result.failure(IllegalStateException("Stok sudah berubah, sisa ${offer.stokTersedia} ${commodity(offer.komoditasId).satuan}."))
        }
        val km = jarak(me, offer)
        val interest = Interest(
            id = newId(),
            offerId = offerId,
            pembeliId = me.id,
            jumlah = jumlah,
            hargaTawar = hargaTawar,
            tanggalButuh = tanggalButuh,
            catatan = catatan.trim(),
            ongkir = km * SampleData.TARIF_PER_KM,
            jarakKm = km,
        )
        interests = interests.let { listOf(interest) + it }
        return Result.success(interest)
    }

    fun cancelInterest(interestId: String): ActionResult {
        val i = interest(interestId) ?: return ActionResult.Error("Pesanan tidak ditemukan.")
        if (i.pembeliId != userId) return ActionResult.Error("Pesanan bukan milikmu.")
        if (i.status != OrderStatus.MENUNGGU) return ActionResult.Error("Tawaran sudah diproses penjual.")
        updateInterest(interestId) { it.copy(status = OrderStatus.DIBATALKAN, alasan = "Dibatalkan pembeli.") }
        return ActionResult.Ok
    }

    fun requestCancel(interestId: String, alasan: String): ActionResult {
        val i = interest(interestId) ?: return ActionResult.Error("Pesanan tidak ditemukan.")
        if (currentUser()?.peran != Role.PEMBELI || i.pembeliId != userId) return ActionResult.Error("Pesanan bukan milikmu.")
        if (i.status != OrderStatus.DITERIMA || i.batalDitolak || i.mintaBatal != null || deliveries.any { it.interestId == i.id && it.status != DeliveryStatus.MENUNGGU_DIJEMPUT }) return ActionResult.Error("Permintaan batal sudah tidak tersedia.")
        if (alasan.isBlank()) return ActionResult.Error("Tulis alasan pembatalan.")
        updateInterest(interestId) { it.copy(mintaBatal = alasan) }
        log(ActivityType.PEMBATALAN, "Pembeli minta pembatalan", alasan)
        return ActionResult.Ok
    }

    private fun pickupError(d: Delivery): String? {
        val i = d.interestId?.let(::interest) ?: return "Pesanan pengiriman tidak ditemukan."
        return when {
            i.status != OrderStatus.DITERIMA -> "Pesanan tidak tersedia untuk dijemput."
            i.mintaBatal != null -> "Menunggu keputusan penjual atas permintaan batal."
            !i.dibayar -> "Menunggu pembayaran dikonfirmasi penjual. Barang belum boleh dijemput."
            d.tanggalJemput > SampleData.today -> "Penjemputan baru tersedia pada ${d.tanggalJemput.sedang()}."
            else -> null
        }
    }

    fun setMitraReady(ready: Boolean) {
        val me = currentUser() ?: return
        if (me.peran != Role.LOGISTIK || !me.terverifikasi || me.diblokir) return
        updateProfile(me.id) { it.copy(mitraSiap = ready) }
        if (ready && !remoteMode) {
            deliveries = deliveries.let { list -> list.map { if (it.mitraId.isEmpty() && it.status in setOf(DeliveryStatus.MENUNGGU_DIJEMPUT, DeliveryStatus.DALAM_PERJALANAN)) it.copy(mitraId = me.id, eta = if (it.status == DeliveryStatus.MENUNGGU_DIJEMPUT) "Menunggu jadwal" else "Dalam perjalanan") else it } }
        }
    }

    fun offerAvailable(offer: Offer): Boolean = offer.bisaDipesan && profile(offer.penjualId)?.diblokir != true

    fun saveDeliveryProof(deliveryId: String, pickup: Boolean, fotoUri: String): ActionResult {
        val d = deliveries.firstOrNull { it.id == deliveryId && it.mitraId == userId }
            ?: return ActionResult.Error("Pengiriman tidak ditemukan.")
        if (d.status == DeliveryStatus.DIBATALKAN) return ActionResult.Error("Pengiriman dibatalkan: ${d.alasanBatal}")
        if (d.status == DeliveryStatus.TERKIRIM) return ActionResult.Error("Pengiriman sudah selesai.")
        if (pickup) pickupError(d)?.let { return ActionResult.Error(it) }
        if (pickup && d.status != DeliveryStatus.MENUNGGU_DIJEMPUT) return ActionResult.Error("Bukti jemput sudah dikonfirmasi.")
        if (!pickup && d.status == DeliveryStatus.MENUNGGU_DIJEMPUT) return ActionResult.Error("Jemput barang lebih dulu.")
        deliveries = deliveries.let { list -> list.map {
            if (it.id != deliveryId) it else if (pickup) it.copy(fotoJemput = true, fotoJemputUri = fotoUri) else it.copy(fotoAntar = true, fotoAntarUri = fotoUri)
        } }
        return ActionResult.Ok
    }

    fun confirmDeliveryProgress(deliveryId: String): ActionResult {
        val d = deliveries.firstOrNull { it.id == deliveryId && it.mitraId == userId }
            ?: return ActionResult.Error("Pengiriman tidak ditemukan.")
        if (d.status == DeliveryStatus.DIBATALKAN) return ActionResult.Error("Pengiriman dibatalkan: ${d.alasanBatal}")
        if (d.status == DeliveryStatus.TERKIRIM) return ActionResult.Error("Pengiriman sudah selesai.")
        val pickup = d.status == DeliveryStatus.MENUNGGU_DIJEMPUT
        if (pickup) pickupError(d)?.let { return ActionResult.Error(it) }
        if (pickup && !d.fotoJemput) return ActionResult.Error("Foto bukti jemput wajib disimpan.")
        if (!pickup && !d.fotoAntar) return ActionResult.Error("Foto bukti antar wajib disimpan.")
        val next = when (d.status) {
            DeliveryStatus.MENUNGGU_DIJEMPUT -> DeliveryStatus.DALAM_PERJALANAN
            DeliveryStatus.DALAM_PERJALANAN -> DeliveryStatus.TERKIRIM
            DeliveryStatus.TERKIRIM, DeliveryStatus.DIBATALKAN -> return ActionResult.Error("Pengiriman tidak bisa diproses.")
        }
        deliveries = deliveries.let { list -> list.map { if (it.id == deliveryId) it.copy(status = next) else it } }
        d.interestId?.let { id -> updateInterest(id) { it.copy(status = if (next == DeliveryStatus.TERKIRIM) OrderStatus.SELESAI else OrderStatus.DIKIRIM) } }
        if (!pickup) log(ActivityType.PENGIRIMAN, "${d.kode} terkirim", "${d.dari} · ${d.ke}")
        val now = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH.mm"))
        deliveries = deliveries.let { list -> list.map {
            if (it.id != deliveryId) it else it.copy(
                menungguAntarUlang = false,
                waktuJemput = if (pickup) now else it.waktuJemput,
                waktuTerkirim = if (pickup) it.waktuTerkirim else now,
                tanggalDijemput = if (pickup) SampleData.today else it.tanggalDijemput,
                tanggalTerkirim = if (pickup) it.tanggalTerkirim else SampleData.today,
                eta = if (pickup) it.eta else "Hari ini, $now",
            )
        } }
        if (pickup) log(ActivityType.PENGIRIMAN, "${d.kode} dijemput", "${d.penjual} · bukti foto tersimpan")
        return ActionResult.Ok
    }

    fun reviewOrder(interestId: String, bintangPenjual: Int, bintangMitra: Int?, komentar: String): ActionResult {
        val i = interest(interestId) ?: return ActionResult.Error("Pesanan tidak ditemukan.")
        if (i.pembeliId != userId) return ActionResult.Error("Hanya pembeli yang bisa memberi ulasan.")
        if (i.status != OrderStatus.SELESAI) return ActionResult.Error("Ulasan bisa diberikan setelah barang sampai.")
        if (i.ulasan != null) return ActionResult.Error("Ulasan sudah dikirim.")
        if (bintangPenjual !in 1..5 || (bintangMitra != null && bintangMitra !in 1..5)) return ActionResult.Error("Pilih 1 sampai 5 bintang.")
        if (komentar.length > 500) return ActionResult.Error("Komentar maksimal 500 karakter.")
        val o = orderOffer(i.offerId)
        updateInterest(interestId) { it.copy(ulasan = Ulasan(bintangPenjual, bintangMitra, komentar.trim(), SampleData.today.toString())) }
        log(ActivityType.TRANSAKSI, "Pesanan diterima pembeli", "${o?.judul.orEmpty()} · $bintangPenjual bintang untuk ${o?.let { sellerOf(it)?.namaTampil }.orEmpty()}")
        return ActionResult.Ok
    }

    fun updateMitraPosition(deliveryId: String, lat: Double, lng: Double): ActionResult {
        val d = deliveries.firstOrNull { it.id == deliveryId && it.mitraId == userId }
            ?: return ActionResult.Error("Pengiriman tidak ditemukan.")
        if (d.status != DeliveryStatus.DALAM_PERJALANAN) return ActionResult.Error("Posisi hanya dikirim saat barang diantar.")
        val now = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH.mm"))
        deliveries = deliveries.map { if (it.id == deliveryId) it.copy(posisiLat = lat, posisiLng = lng, posisiWaktu = now) else it }
        return ActionResult.Ok
    }

    fun reportDeliveryFailure(deliveryId: String, reason: String, fotoUri: String?): ActionResult {
        val d = deliveries.firstOrNull { it.id == deliveryId && it.mitraId == userId }
            ?: return ActionResult.Error("Pengiriman tidak ditemukan.")
        if (d.status != DeliveryStatus.DALAM_PERJALANAN) return ActionResult.Error("Laporan hanya untuk barang yang sudah dijemput.")
        if (reason !in listOf("Pembeli tidak di tempat", "Barang ditolak pembeli", "Alamat tidak ditemukan")) {
            return ActionResult.Error("Pilih alasan gagal antar.")
        }
        if (fotoUri == null) return ActionResult.Error("Foto bukti gagal antar wajib disimpan.")
        deliveries = deliveries.let { list -> list.map {
            if (it.id != deliveryId) it else it.copy(
                menungguAntarUlang = true, alasanGagal = reason, jumlahLaporan = it.jumlahLaporan + 1,
                fotoGagal = true, fotoGagalUri = fotoUri, fotoAntar = false, fotoAntarUri = null, eta = "Menunggu jadwal antar ulang",
            )
        } }
        d.interestId?.let { id -> updateInterest(id) { it.copy(status = OrderStatus.DIKIRIM, mintaBatal = null) } }
        log(ActivityType.PENGIRIMAN, "${d.kode} gagal antar", "$reason · menunggu antar ulang · foto bukti tersimpan")
        return ActionResult.Ok
    }

    fun reviewAdminUser(id: String, approve: Boolean): ActionResult {
        if (currentUser()?.peran != Role.ADMIN) return ActionResult.Error("Hanya admin yang bisa meninjau akun.")
        val user = profile(id) ?: return ActionResult.Error("Akun tidak ditemukan.")
        if (user.diblokir) return ActionResult.Error("Buka blokir akun sebelum meninjau dokumen.")
        if (user.verifikasi != VerificationStatus.MENUNGGU) return ActionResult.Error("Akun ini sudah ditinjau.")
        if (approve) approveUser(id) else rejectUser(id)
        return ActionResult.Ok
    }


    fun setAdminUserBlocked(id: String, blocked: Boolean): ActionResult {
        if (currentUser()?.peran != Role.ADMIN) return ActionResult.Error("Hanya admin yang bisa mengelola akun.")
        val user = profile(id) ?: return ActionResult.Error("Akun tidak ditemukan.")
        if (user.peran == Role.ADMIN) return ActionResult.Error("Akun admin tidak bisa diblokir.")
        if (user.diblokir == blocked) return ActionResult.Ok
        val verification = if (blocked) VerificationStatus.DITOLAK else user.verifikasiSebelumBlokir ?: VerificationStatus.MENUNGGU
        updateProfile(id) {
            it.copy(diblokir = blocked, verifikasi = verification, mitraSiap = !blocked && it.mitraSiap,
                verifikasiSebelumBlokir = if (blocked) it.verifikasi else null)
        }
        if (blocked && user.peran == Role.LOGISTIK && !remoteMode) {
            deliveries = deliveries.let { list -> list.map {
                if (it.mitraId == id && it.status in setOf(DeliveryStatus.MENUNGGU_DIJEMPUT, DeliveryStatus.DALAM_PERJALANAN)) it.copy(mitraId = "", eta = "Mencari mitra") else it
            } }
        }
        log(ActivityType.AKUN, if (blocked) "Akun diblokir" else "Blokir akun dibuka", user.namaTampil)
        return ActionResult.Ok
    }
}
