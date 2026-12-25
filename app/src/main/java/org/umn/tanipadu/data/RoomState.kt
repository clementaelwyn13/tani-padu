package org.umn.tanipadu.data

import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.umn.tanipadu.data.remote.SyncRecord
import org.umn.tanipadu.data.remote.Table
import org.umn.tanipadu.data.remote.activity
import org.umn.tanipadu.data.remote.case
import org.umn.tanipadu.data.remote.delivery
import org.umn.tanipadu.data.remote.order
import org.umn.tanipadu.data.remote.profile
import org.umn.tanipadu.data.remote.record
import org.umn.tanipadu.data.remote.toOffer
import org.umn.tanipadu.data.remote.toRecord

internal class RoomState(val records: List<SyncRecord> = emptyList()) {
    private val visible = records.filterNot { it.deleted }.sortedWith(
        compareByDescending<SyncRecord> { it.updatedAt.toInstant() }.thenBy { it.id },
    ).groupBy { it.table }
    private val cases = visible[Table.CASE].orEmpty().groupBy {
        it.data["orderId"]?.jsonPrimitive?.contentOrNull
    }

    val profiles = visible[Table.PROFILE].orEmpty().map { it.profile() }
    val offers = visible[Table.OFFER].orEmpty().map { it.toOffer() }
    val interests = visible[Table.ORDER].orEmpty().map {
        it.order().copy(kendala = cases[it.id]?.firstOrNull()?.case())
    }
    val deliveries = visible[Table.DELIVERY].orEmpty().map { it.delivery() }
    val activities = visible[Table.ACTIVITY].orEmpty().map { it.activity() }
    val archivedOffers = records.filter { it.deleted && it.table == Table.OFFER }.associate { it.id to it.toOffer() }
}

internal fun String?.toInstant(): Instant = if (this == null) Instant.EPOCH else OffsetDateTime.parse(this).toInstant()

internal fun Interest.toRecords(): List<SyncRecord> = buildList {
    add(record(Table.ORDER, id, copy(kendala = null)))
    kendala?.let {
        val caseId = it.id.ifBlank { "kendala-$id" }
        val row = record(Table.CASE, caseId, it.copy(id = caseId))
        add(row.copy(data = JsonObject(row.data + ("orderId" to JsonPrimitive(id)))))
    }
}

internal fun TransactionDraft.records(): List<SyncRecord> = buildList {
    addAll(profiles.map { record(Table.PROFILE, it.id, it) })
    addAll(offers.map(Offer::toRecord))
    addAll(removedOffers.map { it.toRecord().copy(deleted = true) })
    interests.forEach { addAll(it.toRecords()) }
    addAll(deliveries.map { record(Table.DELIVERY, it.id, it) })
    addAll(activities.map { record(Table.ACTIVITY, it.id, it) })
}

internal fun Offer.sellerSummary(): Profile? = namaPenjual.takeIf { it.isNotBlank() }?.let {
    Profile(penjualId, it, "", peran = Role.PENJUAL, desa = desaPenjual, lat = lat, lng = lng)
}
