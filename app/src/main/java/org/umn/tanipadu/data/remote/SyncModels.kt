package org.umn.tanipadu.data.remote

import java.time.LocalDate
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.umn.tanipadu.data.ActivityLog
import org.umn.tanipadu.data.Delivery
import org.umn.tanipadu.data.Interest
import org.umn.tanipadu.data.Kendala
import org.umn.tanipadu.data.Offer
import org.umn.tanipadu.data.OfferStatus
import org.umn.tanipadu.data.Profile

internal enum class Table(val nameInDb: String) {
    PROFILE("profiles"), OFFER("penawaran"), ORDER("pesanan"), DELIVERY("pengiriman"),
    CASE("kendala"), ACTIVITY("aktivitas");

    val readName: String get() = if (this == PROFILE) "tani_profiles_sync" else nameInDb
    val versionColumn: String get() = if (this == OFFER) "versi" else "version"
}

internal data class RecordKey(val table: Table, val id: String)

@Serializable
internal data class SyncRecord(
    val table: Table,
    val id: String,
    val version: String,
    val data: JsonObject,
    val deleted: Boolean = false,
    val updatedAt: String? = null,
    val drawable: Int? = null,
) {
    val key get() = RecordKey(table, id)
    inline fun <reified T> decode(): T = remoteJson.decodeFromJsonElement(data)
}

@Serializable
internal data class DataRow(
    val id: String,
    val version: String,
    val data: JsonObject,
    val deleted: Boolean,
    @SerialName("updated_at") val updatedAt: String,
) {
    fun toRecord(table: Table) = SyncRecord(table, id, version, data, deleted, updatedAt)
}

@Serializable
internal data class OfferRow(
    val id: String,
    @SerialName("penjual_id") val penjualId: String,
    @SerialName("komoditas_id") val komoditasId: String,
    val judul: String,
    val deskripsi: String,
    @SerialName("jumlah_awal") val jumlahAwal: Int,
    @SerialName("stok_tersedia") val stokTersedia: Int,
    @SerialName("tanggal_panen") val tanggalPanen: String? = null,
    val lat: Double,
    val lng: Double,
    val status: OfferStatus,
    @SerialName("foto_url") val fotoUrl: String? = null,
    @SerialName("nama_penjual") val namaPenjual: String,
    @SerialName("desa_penjual") val desaPenjual: String,
    @SerialName("seller_blocked") val sellerBlocked: Boolean = false,
) {
    fun toOffer(version: String, drawable: Int?) = Offer(
        id, penjualId, komoditasId, judul, deskripsi, jumlahAwal, stokTersedia, tanggalPanen?.let(LocalDate::parse),
        lat, lng, status, drawable, fotoUrl, namaPenjual, desaPenjual, version, sellerBlocked,
    )
}

@Serializable
internal data class OfferResult(
    val versi: String,
    val deleted: Boolean,
    @SerialName("updated_at") val updatedAt: String,
)

internal fun SyncRecord.toOffer(): Offer = decode<OfferRow>().toOffer(version, drawable)

internal fun Offer.toRecord() = record(
    Table.OFFER, id, OfferRow(id, penjualId, komoditasId, judul, deskripsi, jumlahAwal, stokTersedia,
        tanggalPanen?.toString(), lat, lng, status, fotoUri, namaPenjual, desaPenjual, sellerBlocked),
    drawable = foto,
)

internal inline fun <reified T> record(table: Table, id: String, data: T, drawable: Int? = null) =
    SyncRecord(table, id, "", remoteJson.encodeToJsonElement(data).jsonObject, drawable = drawable)

@Serializable
internal data class RowChange(
    val row: SyncRecord,
    val expected: String?,
    val stockFromOrder: Boolean = false,
    val harvestFailed: Boolean = false,
    val fields: List<String> = emptyList(),
    val autoRejected: Boolean = false,
)

@Serializable
internal data class LocalAsset(val path: String, val folder: String) {
    val document get() = folder == "dokumen"
}

internal fun SyncRecord.assets(): List<LocalAsset> {
    val photoFields = when (table) {
        Table.PROFILE -> listOf("fotoProfil" to "profil")
        Table.OFFER -> listOf("foto_url" to "panen")
        Table.DELIVERY -> listOf("fotoJemputUri" to "bukti", "fotoAntarUri" to "bukti", "fotoGagalUri" to "bukti")
        Table.CASE -> listOf("fotoUri" to "kendala")
        else -> emptyList()
    }
    val photos = photoFields.mapNotNull { (field, folder) ->
        data[field]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("/") || it.startsWith("file://") }
            ?.let { LocalAsset(it, folder) }
    }
    val documents = if (table == Table.PROFILE) decode<Profile>().dokumen.filter { it.startsWith("/") }
        .map { LocalAsset(it, "dokumen") } else emptyList()
    return photos + documents
}

internal fun newId(): String = UUID.randomUUID().toString()

internal fun SyncRecord.profile() = decode<Profile>()
internal fun SyncRecord.order() = decode<Interest>()
internal fun SyncRecord.delivery() = decode<Delivery>()
internal fun SyncRecord.case() = decode<Kendala>()
internal fun SyncRecord.activity() = decode<ActivityLog>()
