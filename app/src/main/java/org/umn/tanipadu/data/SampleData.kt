package org.umn.tanipadu.data

import org.umn.tanipadu.R
import org.umn.tanipadu.util.jarakKm
import org.umn.tanipadu.util.sedang
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.sin

object SampleData {

    val today: LocalDate get() = LocalDate.now(java.time.ZoneId.of("Asia/Jakarta"))

    const val DEMO_PASSWORD = "demo12345"
    const val TARIF_PER_KM = 5_000

    val commodities = listOf(
        Commodity("beras", "Beras Premium", "Beras", "kg", R.drawable.img_beras),
        Commodity("cabai", "Cabai Merah", "Cabai", "kg", R.drawable.img_cabai),
        Commodity("bawang", "Bawang Merah", "Bawang", "kg", R.drawable.img_bawang),
        Commodity("jagung", "Jagung", "Jagung", "kg", R.drawable.img_jagung),
        Commodity("tomat", "Tomat", "Tomat", "kg", R.drawable.img_tomat),
        Commodity("telur", "Telur Ayam", "Telur", "butir", R.drawable.img_telur),
    )

    private data class Seed(val id: String, val hariIni: Int, val persenMinggu: Double)

    private val seeds = listOf(
        Seed("beras", 14_500, 1.4),
        Seed("cabai", 45_000, 12.5),
        Seed("bawang", 35_000, -6.1),
        Seed("jagung", 8_000, 1.5),
        Seed("tomat", 12_000, -3.2),
        Seed("telur", 2_800, 2.2),
    )

    fun initialPrices(date: LocalDate): List<PricePoint> = seeds.flatMap { s ->
        val mingguLalu = (s.hariIni / (1 + s.persenMinggu / 100)).roundToInt()
        val awal = (mingguLalu * (1 - s.persenMinggu / 300)).roundToInt()
        (29 downTo 0).map { hariLalu ->
            val base = when {
                hariLalu >= 7 -> awal + (mingguLalu - awal) * (29 - hariLalu) / 22.0
                else -> mingguLalu + (s.hariIni - mingguLalu) * (7 - hariLalu) / 7.0
            }
            val wiggle = if (hariLalu == 0 || hariLalu == 7) 0.0 else sin(hariLalu * 1.7) * s.hariIni * 0.012
            PricePoint(s.id, date.minusDays(hariLalu.toLong()), (base + wiggle).roundToInt(), PriceSource.DATA_AWAL)
        }
    }

    val wilayahDesa = listOf(
        Triple("Desa Ranca Bango, Rajeg", -6.0870, 106.5260),
        Triple("Desa Mauk Barat, Mauk", -6.0620, 106.5100),
        Triple("Desa Kresek, Kresek", -6.1150, 106.3900),
        Triple("Desa Sepatan, Sepatan", -6.1180, 106.5800),
        Triple("Desa Bitung Jaya, Cikupa", -6.2330, 106.5100),
        Triple("Desa Pasar Kemis, Pasar Kemis", -6.1650, 106.5700),
        Triple("Desa Balaraja, Balaraja", -6.2000, 106.4500),
        Triple("Desa Sukamanah, Rajeg", -6.1000, 106.5200),
        Triple("Desa Mekarsari, Rajeg", -6.0750, 106.5450),
        Triple("Desa Ketapang, Mauk", -6.0450, 106.5300),
        Triple("Desa Marga Mulya, Mauk", -6.0700, 106.4900),
        Triple("Desa Renged, Kresek", -6.1300, 106.4000),
        Triple("Desa Pasir Ampo, Kresek", -6.1000, 106.3800),
        Triple("Desa Kayu Bongkok, Sepatan", -6.1000, 106.5700),
        Triple("Desa Pondok Jaya, Sepatan", -6.1250, 106.5950),
        Triple("Desa Cikupa, Cikupa", -6.2250, 106.5200),
        Triple("Desa Talaga, Cikupa", -6.2100, 106.5350),
        Triple("Desa Sukadiri, Sukadiri", -6.0800, 106.5600),
        Triple("Desa Kronjo, Kronjo", -6.0600, 106.4200),
    )

    private fun penjual(id: String, nama: String, email: String, usaha: String, desa: Int, wa: String, anggota: Int) =
        wilayahDesa[desa].let { (d, lat, lng) ->
            Profile(id, nama, email, Role.PENJUAL, usaha, d, wa, lat, lng, VerificationStatus.DISETUJUI, emptyList(), anggota)
        }

    private fun pembeli(id: String, nama: String, email: String, usaha: String, desa: Int, wa: String, status: VerificationStatus = VerificationStatus.DISETUJUI) =
        wilayahDesa[desa].let { (d, lat, lng) ->
            Profile(id, nama, email, Role.PEMBELI, usaha, d, wa, lat, lng, status, emptyList())
        }

    private val alamatContoh = mapOf(
        "p-rajeg" to "Jl. Raya Rajeg No. 12, RT 03/RW 02, depan balai desa",
        "p-mauk" to "Kp. Mauk Barat RT 01/RW 04, gudang gabah sebelah masjid",
        "p-kresek" to "Jl. Kresek Raya Km 3, RT 02/RW 01, dekat SDN Kresek 2",
        "p-sepatan" to "Kp. Sepatan Timur RT 05/RW 03, belakang pasar",
        "p-cikupa" to "Jl. Bitung Raya No. 8, RT 04/RW 02, samping kantor desa",
        "b-barokah" to "Ruko Pasar Kemis Indah Blok B2 No. 5",
        "b-padang" to "Jl. Raya Sepatan No. 21, seberang alfamart",
        "b-busri" to "Jl. Ranca Bango RT 02/RW 01, warung cat hijau",
        "b-linjo" to "Jl. Raya Balaraja Km 2, depan pangkalan ojek",
        "m-anto" to "Jl. Raya Rajeg No. 40, pangkalan pikap",
        "m-dedi" to "Kp. Ranca Bango RT 06/RW 02",
        "p-ragon" to "Kp. Sukamaju RT 01/RW 05, Mauk",
    )

    val profiles = listOf(
        penjual("p-rajeg", "Pak Hendra", "hendra@example.com", "Gapoktan Rajeg", 0, "", 40),
        penjual("p-mauk", "Pak Darto", "darto@example.com", "Gapoktan Mauk", 1, "", 32),
        penjual("p-kresek", "Bu Sumi", "sumi@example.com", "Gapoktan Kresek", 2, "", 27),
        penjual("p-sepatan", "Pak Udin", "udin@example.com", "Gapoktan Sepatan", 3, "", 35),
        penjual("p-cikupa", "Pak Jaja", "jaja@example.com", "Gapoktan Cikupa", 4, "", 22),
        pembeli("b-barokah", "Bu Ratna", "ratna@example.com", "Katering Barokah", 5, ""),
        pembeli("b-padang", "Uda Rizal", "rizal@example.com", "Restoran Padang Jaya", 6, ""),
        pembeli("b-busri", "Bu Sri", "sri@example.com", "Warung Makan Bu Sri", 0, ""),
        Profile(
            "m-anto", "Pak Anto", "anto@example.com", Role.LOGISTIK, "Mitra pengantar", wilayahDesa[0].first,
            "", -6.0870, 106.5260, VerificationStatus.DISETUJUI, emptyList(), wilayah = "Kab. Tangerang",
        ),
        Profile(
            "m-dedi", "Pak Dedi", "dedi@example.com", Role.LOGISTIK, "Mitra pengantar", wilayahDesa[0].first,
            "", -6.0870, 106.5260, VerificationStatus.MENUNGGU, emptyList(),
        ),
        Profile(
            "p-ragon", "Pak Ragon", "ragon@example.com", Role.PENJUAL, "Kelompok Tani Sukamaju", wilayahDesa[1].first,
            "", -6.0620, 106.5100, VerificationStatus.MENUNGGU, emptyList(), 18,
        ),
        pembeli("b-linjo", "Pak Linjo", "linjo@example.com", "Warung Nasi Pak Linjo", 6, "", VerificationStatus.MENUNGGU),
    ).map { it.copy(alamat = alamatContoh[it.id].orEmpty()) }

    val offers = listOf(
        Offer("o-1", "p-rajeg", "cabai", "Cabai Merah Keriting",
            "Cabai merah keriting hasil panen anggota Gapoktan Rajeg. Dipetik saat panen, dikemas per 10 kg. Pembeli boleh mengambil sebagian stok.",
            200, 200, today.plusDays(3), -6.0870, 106.5260),
        Offer("o-2", "p-rajeg", "beras", "Beras Premium",
            "Beras premium dari padi Ciherang, digiling di penggilingan desa dan dikemas karung 25 kg.",
            500, 500, today.plusDays(17), -6.0870, 106.5260),
        Offer("o-3", "p-rajeg", "jagung", "Jagung Manis Pipilan",
            "Jagung manis dipipil setelah panen, cocok untuk katering dan jajanan.",
            300, 0, today.minusDays(22), -6.0870, 106.5260, OfferStatus.HABIS),
        Offer("o-4", "p-rajeg", "bawang", "Bawang Merah",
            "Bawang merah lokal ukuran sedang, sudah dijemur 3 hari.",
            150, 150, today.plusDays(11), -6.0870, 106.5260),
        Offer("o-5", "p-mauk", "beras", "Beras Premium",
            "Beras premium Gapoktan Mauk, kadar air rendah sehingga tahan disimpan.",
            500, 400, today, -6.0620, 106.5100),
        Offer("o-6", "p-kresek", "jagung", "Jagung Manis Pipilan",
            "Jagung manis Kresek, dipipil dan dikemas per 20 kg.",
            400, 320, today.minusDays(1), -6.1150, 106.3900),
        Offer("o-7", "p-sepatan", "tomat", "Tomat Segar",
            "Tomat merah segar, dipetik setengah matang supaya tahan di perjalanan.",
            150, 150, today.plusDays(19), -6.1180, 106.5800),
        Offer("o-8", "p-cikupa", "telur", "Telur Ayam Kampung",
            "Telur ayam kampung dari peternak anggota Gapoktan Cikupa. Sudah tersedia dan siap kirim.",
            1000, 1000, null, -6.2330, 106.5100),
        Offer("o-9", "p-mauk", "bawang", "Bawang Merah Brebes",
            "Bibit Brebes yang ditanam di Mauk. Umbi besar, cocok untuk sambal dan bumbu dasar.",
            350, 350, today.plusDays(9), -6.0620, 106.5100),
        Offer("o-10", "p-sepatan", "cabai", "Cabai Rawit Merah",
            "Cabai rawit merah pedas, panen bertahap setiap minggu.",
            120, 25, today, -6.1180, 106.5800),
        Offer("o-11", "p-kresek", "beras", "Beras Pandan Wangi",
            "Beras pandan wangi Kresek. Penawaran ditutup karena stok dipakai untuk kebutuhan anggota.",
            200, 200, today.plusDays(40), -6.1150, 106.3900, OfferStatus.DITUTUP),
    ).map { offer ->
        val seller = profiles.first { it.id == offer.penjualId }
        offer.copy(namaPenjual = seller.namaTampil, desaPenjual = seller.desa)
    }

    private fun interest(
        id: String, offerId: String, pembeliId: String, jumlah: Int, harga: Int, butuhPlus: Long,
        catatan: String = "", status: OrderStatus = OrderStatus.MENUNGGU, alasan: String = "", mintaBatal: String? = null, dibayar: Boolean = status in setOf(OrderStatus.DIKIRIM, OrderStatus.SELESAI), kendala: Kendala? = null,
    ): Interest {
        val o = offers.first { it.id == offerId }
        val b = profiles.first { it.id == pembeliId }
        val km = jarakKm(b.lat, b.lng, o.lat, o.lng)
        val butuh = (o.tanggalPanen?.takeIf { it.isAfter(today) } ?: today).plusDays(butuhPlus)
        return Interest(id, offerId, pembeliId, jumlah, harga, butuh, catatan, km * TARIF_PER_KM, km, status, alasan, mintaBatal, dibayar = dibayar, kendala = kendala)
    }

    val interests = listOf(
        interest("i-1", "o-1", "b-barokah", 30, 43_000, 5, "Untuk pesanan hajatan, mohon cabai yang segar."),
        interest("i-2", "o-1", "b-padang", 50, 45_000, 1),
        interest("i-3", "o-1", "b-busri", 10, 46_000, 0),
        interest("i-4", "o-5", "b-barokah", 100, 14_000, 2, status = OrderStatus.DITERIMA, dibayar = true),
        interest("i-5", "o-4", "b-barokah", 15, 30_000, 3, status = OrderStatus.DITOLAK, alasan = "Harga terlalu jauh di bawah harga pasar."),
        interest("i-6", "o-6", "b-barokah", 80, 7_800, 2, status = OrderStatus.DIKIRIM, kendala = Kendala("Terlambat", "Barang belum tiba sesuai jadwal katering.", Role.PEMBELI, false, KendalaStatus.DILAPORKAN)),
        interest("i-7", "o-7", "b-barokah", 20, 11_500, 4),
        interest("i-8", "o-3", "b-padang", 300, 8_000, 0, status = OrderStatus.SELESAI),
        interest("i-9", "o-10", "b-barokah", 15, 52_000, 1, status = OrderStatus.SELESAI),
        interest("i-10", "o-9", "b-padang", 40, 34_000, 2, status = OrderStatus.DIBATALKAN, alasan = "Pembeli batal: acara diundur."),
        interest("i-11", "o-10", "b-padang", 80, 50_000, 1, status = OrderStatus.DITERIMA, mintaBatal = "Kebutuhan batal, acara diundur ke bulan depan.", dibayar = false),
    )

    private fun ongkirOf(interestId: String): Int = interests.first { it.id == interestId }.ongkir

    val deliveries = listOf(
        Delivery("d-1", "D001", "i-4", "m-anto", "beras", "100 kg", "Mauk", "Pasar Kemis", "Gapoktan Mauk", "Katering Barokah", "Hari ini, 14.30", ongkirOf("i-4"), DeliveryStatus.MENUNGGU_DIJEMPUT, jadwalJemput = "08.00", jadwalAntar = "14.30", tanggalJemput = maxOf(offers.first { it.id == "o-5" }.tanggalPanen ?: today, today)),
        Delivery("d-2", "D002", "i-11", "m-anto", "cabai", "80 kg", "Sepatan", "Balaraja", "Gapoktan Sepatan", "Restoran Padang Jaya", "Hari ini, 18.00", ongkirOf("i-11"), DeliveryStatus.MENUNGGU_DIJEMPUT, jadwalJemput = "09.30", jadwalAntar = "18.00", tanggalJemput = maxOf(offers.first { it.id == "o-10" }.tanggalPanen ?: today, today)),
        Delivery("d-3", "D003", "i-6", "m-anto", "jagung", "80 kg", "Kresek", "Pasar Kemis", "Gapoktan Kresek", "Katering Barokah", "Hari ini, 15.30", ongkirOf("i-6"), DeliveryStatus.DALAM_PERJALANAN, jadwalJemput = "07.30", jadwalAntar = "15.30", tanggalDijemput = today),
        Delivery("d-4", "D000", "i-8", "m-anto", "jagung", "300 kg", "Rajeg", "Balaraja", "Gapoktan Rajeg", "Restoran Padang Jaya", "Selesai", ongkirOf("i-8"), DeliveryStatus.TERKIRIM, tanggalJemput = today.minusDays(3), tanggalDiterima = today.minusDays(3), tanggalDijemput = today.minusDays(3), tanggalTerkirim = today.minusDays(1)),
        Delivery("d-5", "D004", "i-10", "m-anto", "bawang", "40 kg", "Mauk", "Balaraja", "Gapoktan Mauk", "Restoran Padang Jaya", "Dibatalkan", ongkirOf("i-10"), DeliveryStatus.DIBATALKAN, tanggalJemput = offers.first { it.id == "o-9" }.tanggalPanen ?: today, tanggalDiterima = today.minusDays(1), alasanBatal = "Pembeli batal: acara diundur."),
        Delivery("d-6", "D006", "i-9", "m-anto", "cabai", "15 kg", "Sepatan", "Pasar Kemis", "Gapoktan Sepatan", "Katering Barokah", "Selesai", ongkirOf("i-9"), DeliveryStatus.TERKIRIM, tanggalDijemput = today, tanggalTerkirim = today),
    )

    val activities = listOf(
        ActivityLog("a-kendala", ActivityType.KENDALA, "Kendala dilaporkan pembeli", "D003 · Katering Barokah · Terlambat", "Hari ini"),
        ActivityLog("a-1", ActivityType.AKUN, "Akun baru terdaftar", "Pak Linjo · Pembeli · 10 menit lalu", "Hari ini"),
        ActivityLog("a-2", ActivityType.PENGIRIMAN, "D003 Jagung dijemput", "Kresek → Pasar Kemis · 1 jam lalu", "Hari ini"),
        ActivityLog("a-3", ActivityType.TRANSAKSI, "Gapoktan Mauk menerima tawaran", "Beras Premium · 100 kg · Rp14.000/kg · Katering Barokah", "Hari ini"),
        ActivityLog("a-4", ActivityType.PEMBATALAN, "Restoran Padang Jaya minta pembatalan", "Cabai Rawit Merah · 80 kg · menunggu keputusan penjual", "Hari ini"),
        ActivityLog("a-5", ActivityType.PEMBATALAN, "Transaksi dibatalkan", "Bawang Merah Brebes · 40 kg · pembeli batal", "Kemarin", tanggal = today.minusDays(1)),
        ActivityLog("a-6", ActivityType.PENGIRIMAN, "D000 Jagung Manis terkirim", "Rajeg → Balaraja · pesanan selesai", "Kemarin", tanggal = requireNotNull(deliveries.first { it.kode == "D000" }.tanggalTerkirim)),
        ActivityLog("a-7", ActivityType.PENGIRIMAN, "D005 gagal antar", "Pembeli tidak di tempat · menunggu antar ulang · foto bukti tersimpan", "Kemarin", tanggal = today.minusDays(1)),
        ActivityLog("a-8", ActivityType.AKUN, "Akun baru terdaftar", "Pak Dedi · Mitra Logistik · Rajeg", "3 hari lalu", tanggal = today.minusDays(3)),
        ActivityLog("a-9", ActivityType.TRANSAKSI, "Gapoktan Rajeg menerima tawaran", "Jagung · 300 kg · Restoran Padang Jaya", "3 hari lalu", tanggal = today.minusDays(3), volumeKg = 300, nilaiTransaksi = 2_400_000),
        ActivityLog("a-10", ActivityType.AKUN, "Akun baru terdaftar", "Pak Ragon · Penjual · Mauk", "10 hari lalu", tanggal = today.minusDays(10)),
        ActivityLog("a-11", ActivityType.TRANSAKSI, "Tawaran beras diterima", "Beras Premium · 200 kg · Katering Barokah", "10 hari lalu", tanggal = today.minusDays(10), volumeKg = 200, nilaiTransaksi = 2_900_000),
        ActivityLog("a-12", ActivityType.PENGIRIMAN, "D000 dijemput", "Rajeg → Balaraja · 300 kg", "3 hari lalu", tanggal = today.minusDays(3)),
    )
}
