package org.umn.tanipadu.data

import androidx.annotation.DrawableRes
import java.time.LocalDate
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("TaniLocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

@Serializable
enum class Role(val label: String) {
    PENJUAL("Penjual"),
    PEMBELI("Pembeli"),
    LOGISTIK("Mitra Logistik"),
    ADMIN("Admin"),
}

@Serializable
enum class VerificationStatus(val label: String) {
    BELUM_LENGKAP("Belum lengkap"),
    MENUNGGU("Menunggu verifikasi"),
    DISETUJUI("Terverifikasi"),
    DITOLAK("Ditolak"),
}

@Serializable
data class Profile(
    val id: String,
    val nama: String,
    val email: String,
    val peran: Role? = null,
    val namaUsaha: String = "",
    val desa: String = "",
    val noWa: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val verifikasi: VerificationStatus = VerificationStatus.BELUM_LENGKAP,
    val dokumen: List<String> = emptyList(),
    val anggota: Int = 0,
    val wilayah: String = "",
    val diblokir: Boolean = false,
    val fotoProfil: String? = null,
    val alamat: String = "",
    val gpsLat: Double? = null,
    val gpsLng: Double? = null,
    val mitraSiap: Boolean = false,
    val verifikasiSebelumBlokir: VerificationStatus? = null,
) {
    val initials: String
        get() = nama.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }

    val namaTampil: String get() = namaUsaha.ifBlank { nama }
    val whatsapp: String get() = noWa
    val verificationFiles: List<String> get() = dokumen.filter { it.startsWith("/") || it.startsWith("dokumen:") }
    val inisialUsaha: String
        get() = namaTampil.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    val terverifikasi: Boolean get() = verifikasi == VerificationStatus.DISETUJUI
}

data class Commodity(
    val id: String,
    val nama: String,
    val namaPendek: String,
    val satuan: String,
    @param:DrawableRes val gambar: Int,
    val gambarUrl: String? = null,
)

@kotlinx.serialization.Serializable
enum class OfferStatus(val label: String) {
    AKTIF("Aktif"),
    HABIS("Terjual habis"),
    DITUTUP("Ditutup"),
}

data class Offer(
    val id: String,
    val penjualId: String,
    val komoditasId: String,
    val judul: String,
    val deskripsi: String,
    val jumlahAwal: Int,
    val stokTersedia: Int,
    val tanggalPanen: LocalDate?,
    val lat: Double,
    val lng: Double,
    val status: OfferStatus = OfferStatus.AKTIF,
    @param:DrawableRes val foto: Int? = null,
    val fotoUri: String? = null,
    val namaPenjual: String = "",
    val desaPenjual: String = "",
    val versi: String = "seed",
    val sellerBlocked: Boolean = false,
) {
    val terjual: Int get() = jumlahAwal - stokTersedia
    val bisaDipesan: Boolean get() = status == OfferStatus.AKTIF && stokTersedia > 0 && !sellerBlocked
}

@Serializable
enum class OrderStatus(val label: String) {
    MENUNGGU("Menunggu"),
    DITERIMA("Diterima"),
    DIKIRIM("Dikirim"),
    SELESAI("Selesai"),
    DITOLAK("Ditolak"),
    DIBATALKAN("Dibatalkan"),
}

enum class OrderTab(val label: String, val statuses: Set<OrderStatus>) {
    SEMUA("Semua", OrderStatus.entries.toSet()),
    MENUNGGU("Menunggu", setOf(OrderStatus.MENUNGGU)),
    DIPROSES("Diproses", setOf(OrderStatus.DITERIMA, OrderStatus.DIKIRIM)),
    RIWAYAT("Riwayat", setOf(OrderStatus.SELESAI, OrderStatus.DITOLAK, OrderStatus.DIBATALKAN)),
}

@Serializable
enum class KendalaStatus { DILAPORKAN, SELESAI }

@Serializable
data class Kendala(
    val alasan: String,
    val catatan: String,
    val pelapor: Role,
    val adaFoto: Boolean,
    val status: KendalaStatus,
    val keputusan: String = "",
    val fotoUri: String? = null,
    val id: String = "",
)

@Serializable
data class Ulasan(
    val bintangPenjual: Int,
    val bintangMitra: Int? = null,
    val komentar: String = "",
    val tanggal: String = "",
)

@Serializable
data class Rating(val rata: Double, val jumlah: Int)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Interest(
    val id: String,
    val offerId: String,
    val pembeliId: String,
    val jumlah: Int,
    val hargaTawar: Int,
    @Serializable(with = LocalDateSerializer::class) val tanggalButuh: LocalDate,
    val catatan: String,
    val ongkir: Int,
    val jarakKm: Int,
    val status: OrderStatus = OrderStatus.MENUNGGU,
    val alasan: String = "",
    val mintaBatal: String? = null,
    val batalDitolak: Boolean = false,
    val dibayar: Boolean = false,
    val kendala: Kendala? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val ulasan: Ulasan? = null,
) {
    val perluUlasan: Boolean get() = status == OrderStatus.SELESAI && ulasan == null
    val kendalaTerbuka: Boolean get() = kendala?.status == KendalaStatus.DILAPORKAN
    val bisaLaporKendala: Boolean get() = status in setOf(OrderStatus.DIKIRIM, OrderStatus.SELESAI) && !kendalaTerbuka
    val perluTindakanPenjual: Boolean get() = status == OrderStatus.MENUNGGU || (status == OrderStatus.DITERIMA && (!dibayar || mintaBatal != null))
    val totalBarang: Long get() = jumlah.toLong() * hargaTawar
    val total: Long get() = totalBarang + ongkir
}

@kotlinx.serialization.Serializable
enum class PriceSource { DATA_AWAL, KONSUMEN, PRODUSEN, PIHPS, INFO_PANGAN }

data class PricePoint(
    val komoditasId: String,
    val tanggal: LocalDate,
    val harga: Int,
    val sumber: PriceSource,
    val namaPanel: String = "",
    val butirPerKg: Int = 1,
)

data class PriceSummary(
    val commodity: Commodity,
    val riwayat: List<PricePoint>,
    val model: org.umn.tanipadu.data.forecast.PriceForecast?,
) {
    val terbaru: PricePoint get() = riwayat.last()
    val hargaHariIni: Int get() = terbaru.harga
    val perubahanPersen: Double? get() {
        val target = terbaru.tanggal.minusDays(7)
        val week = riwayat.lastOrNull {
            it.hasSameBasis(terbaru) && it.tanggal <= target && it.tanggal >= target.minusDays(2)
        } ?: return null
        return (hargaHariIni - week.harga) * 100.0 / week.harga
    }

    fun forecast(hari: Int) = model?.daysAhead(hari)
}

internal fun PricePoint.hasSameBasis(other: PricePoint): Boolean =
    sumber == other.sumber && namaPanel == other.namaPanel && butirPerKg == other.butirPerKg

@Serializable
enum class DeliveryStatus(val label: String) {
    MENUNGGU_DIJEMPUT("Menunggu dijemput"),
    DALAM_PERJALANAN("Dalam perjalanan"),
    TERKIRIM("Terkirim"),
    DIBATALKAN("Dibatalkan"),
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Delivery(
    val id: String,
    val kode: String,
    val interestId: String?,
    val mitraId: String,
    val komoditasId: String,
    val jumlah: String,
    val dari: String,
    val ke: String,
    val penjual: String,
    val pembeli: String,
    val eta: String,
    val ongkir: Int,
    val status: DeliveryStatus,
    val fotoJemput: Boolean = false,
    val fotoAntar: Boolean = false,
    val menungguAntarUlang: Boolean = false,
    val alasanGagal: String = "",
    val jumlahLaporan: Int = 0,
    val fotoGagal: Boolean = false,
    val waktuJemput: String = "",
    val waktuTerkirim: String = "",
    val jadwalJemput: String = "",
    val jadwalAntar: String = "",
    @Serializable(with = LocalDateSerializer::class) val tanggalJemput: LocalDate = SampleData.today,
    @Serializable(with = LocalDateSerializer::class) val tanggalDiterima: LocalDate = SampleData.today,
    @Serializable(with = LocalDateSerializer::class) val tanggalDijemput: LocalDate? = null,
    @Serializable(with = LocalDateSerializer::class) val tanggalTerkirim: LocalDate? = null,
    val alasanBatal: String = "",
    val fotoJemputUri: String? = null,
    val fotoAntarUri: String? = null,
    val fotoGagalUri: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val posisiLat: Double? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val posisiLng: Double? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val posisiWaktu: String? = null,
)

@Serializable
enum class ActivityType { AKUN, TRANSAKSI, PENGIRIMAN, PEMBATALAN, KENDALA }

@Serializable
data class ActivityLog(
    val id: String,
    val jenis: ActivityType,
    val judul: String,
    val detail: String,
    val waktu: String,
    @Serializable(with = LocalDateSerializer::class) val tanggal: LocalDate = SampleData.today,
    val volumeKg: Int = 0,
    val nilaiTransaksi: Long = 0,
)

sealed interface ActionResult {
    data object Ok : ActionResult
    data class Error(val message: String) : ActionResult
}

fun documentName(reference: String): String =
    reference.substringAfterLast('/').let { if ('/' in reference) it.substringAfter('_') else it }
