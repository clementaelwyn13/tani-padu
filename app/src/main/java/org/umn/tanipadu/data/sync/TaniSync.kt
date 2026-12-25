package org.umn.tanipadu.data.sync

import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.umn.tanipadu.data.KendalaStatus
import org.umn.tanipadu.data.OrderStatus
import org.umn.tanipadu.data.Role
import org.umn.tanipadu.data.RoomState
import org.umn.tanipadu.data.local.PendingOp
import org.umn.tanipadu.data.local.TaniLocalDataSource
import org.umn.tanipadu.data.remote.LocalAsset
import org.umn.tanipadu.data.remote.RecordKey
import org.umn.tanipadu.data.remote.RejectedChange
import org.umn.tanipadu.data.remote.RowChange
import org.umn.tanipadu.data.remote.SyncRecord
import org.umn.tanipadu.data.remote.Table
import org.umn.tanipadu.data.remote.TaniRemoteDataSource
import org.umn.tanipadu.data.remote.remoteJson
import org.umn.tanipadu.data.toInstant

sealed interface SyncStatus {
    data object Local : SyncStatus
    data object Loading : SyncStatus
    data class Offline(val pending: Int) : SyncStatus
    data class Pending(val count: Int) : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val last: Long) : SyncStatus
    data class Failed(val message: String) : SyncStatus
}

internal const val LAST_SYNC = "last_sync"
internal const val SYNC_ERROR = "sync_error"
internal const val UPLOAD = "UPLOAD"

internal val PendingOp.key get() = RecordKey(Table.valueOf(entity), entityId)

internal class TaniSync(
    private val local: TaniLocalDataSource,
    private val remote: TaniRemoteDataSource,
    private val notifications: TaniNotifications,
    private val message: (String) -> Unit,
) {
    suspend fun synchronize(account: String) {
        remote.authorize(account)
        try {
            push(account)
            pull(account)
        } catch (e: RestException) {
            if (e.statusCode != 401) throw e
            remote.refresh()
            push(account)
            pull(account)
        }
    }

    private suspend fun push(account: String) {
        val batchList = local.pending(account).groupBy { it.batchId }
        var adaPenolakan = false
        for ((batchId, operations) in batchList) {
            val writes = operations.filter { it.op != UPLOAD }
            val changes = writes.map { remoteJson.decodeFromString<RowChange>(it.payload) }
            val keys = writes.map { it.key }.toSet()
            val rejection = try {
                if (changes.any { it.expected != null && local.value(account, "failed:${it.expected}") != null }) {
                    throw RejectedChange("Perubahan sebelumnya ditolak. Coba ulangi dari data terbaru.")
                }
                val uploaded = uploadFiles(account, operations.filter { it.op == UPLOAD })
                remote.apply(batchId, changes.map { it.withUploads(uploaded) })
                null
            } catch (e: RejectedChange) {
                e.message
            } catch (e: RestException) {
                if (e.statusCode !in listOf(400, 403, 409, 413, 422)) {
                    recordAttempt(operations, "Server belum dapat dihubungi. Sinkronisasi akan dicoba lagi.")
                    throw e
                }
                e.error.takeIf { it.startsWith("Tani: ") }?.removePrefix("Tani: ")
                    ?: "Server menolak perubahan. Periksa akun dan kondisi transaksi terbaru."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                recordAttempt(operations, "Koneksi terputus. Sinkronisasi akan dicoba lagi.")
                throw e
            }
            val authoritative = keys.associateWith { remote.find(it) }
            local.transaction {
                if (rejection == null) {
                    local.finish(account, batchId)
                    val count = local.value(account, "synced_count")?.toIntOrNull() ?: 0
                    local.value(account, "synced_count", (count + 1).toString())
                    if (local.value(account, LAST_SYNC) != null) {
                        local.value(account, LAST_SYNC, System.currentTimeMillis().toString())
                    }
                } else {
                    local.update(operations.map { it.copy(failed = true, lastError = rejection, attempt = it.attempt + 1) })
                    changes.forEach { local.value(account, "failed:${it.row.version}", "1") }
                    local.value(account, SYNC_ERROR, rejection)
                }
                val pending = local.pending(account).map { it.key }.toSet()
                authoritative.filterKeys { it !in pending }.forEach { (key, row) ->
                    if (row == null) local.remove(account, key) else local.save(account, row)
                }
            }
            if (rejection != null) adaPenolakan = true
            rejection?.let(message)
        }
        if (!adaPenolakan) local.clearValue(account, SYNC_ERROR)
    }

    private suspend fun recordAttempt(operations: List<PendingOp>, reason: String) {
        local.update(operations.map { it.copy(attempt = it.attempt + 1, lastError = reason) })
    }

    private suspend fun uploadFiles(account: String, operations: List<PendingOp>): Map<String, String> = buildMap {
        for (op in operations) {
            val asset = remoteJson.decodeFromString<LocalAsset>(op.payload)
            val cacheKey = "uploaded:${asset.folder}:${asset.path}"
            val url = local.value(account, cacheKey) ?: remote.upload(account, asset).also {
                local.value(account, cacheKey, it)
            }
            put(asset.path, url)
        }
    }

    private fun RowChange.withUploads(uploaded: Map<String, String>): RowChange {
        if (uploaded.isEmpty()) return this
        val data = row.data.mapValues { (_, value) ->
            when (value) {
                is JsonPrimitive -> uploaded[value.contentOrNull]?.let(::JsonPrimitive) ?: value
                is JsonArray -> JsonArray(value.map { item ->
                    val path = (item as? JsonPrimitive)?.contentOrNull
                    uploaded[path]?.let(::JsonPrimitive) ?: item
                })
                else -> value
            }
        }
        return copy(row = row.copy(data = JsonObject(data)))
    }

    private suspend fun pull(account: String) {
        val known = local.records(account).associateBy { it.key }
        val changes = mutableMapOf<RecordKey, SyncRecord?>()
        val cursors = mutableMapOf<Table, String>()
        for (table in Table.entries) {
            val cursor = local.value(account, cursorKey(table))
            val delta = remote.changesSince(table, cursor).associateBy { it.id }
            val visible = remote.visibleVersions(table)
            for ((id, version) in visible) {
                val key = RecordKey(table, id)
                if (known[key]?.version == version) continue
                changes[key] = delta[id]?.takeIf { it.version == version } ?: remote.find(key)
            }
            known.keys.filter { it.table == table && it.id !in visible }.forEach { changes[it] = null }
            val latest = delta.values.mapNotNull { it.updatedAt }.maxByOrNull { it.toInstant() }
            if (latest != null) cursors[table] = latest
        }
        val result = local.transaction {
            val previous = RoomState(local.records(account))
            val pending = local.pending(account).map { it.key }.toSet()
            changes.filterKeys { it !in pending }.forEach { (key, row) ->
                if (row == null) local.remove(account, key) else local.save(account, row)
            }
            cursors.forEach { (table, date) -> local.value(account, cursorKey(table), date) }
            val baseline = local.value(account, LAST_SYNC) != null
            local.value(account, LAST_SYNC, System.currentTimeMillis().toString())
            val count = local.value(account, "synced_count")?.toIntOrNull() ?: 0
            local.clearValue(account, "synced_count")
            PullResult(previous, RoomState(local.records(account)), baseline, count)
        }
        if (result.baseline) notifyChanges(account, result.before, result.after)
        if (result.sent > 0) notifications.show("sync", "Sinkronisasi selesai", "${result.sent} perubahan tersinkron")
    }

    private fun cursorKey(table: Table) = "last_pulled_at:${table.nameInDb}"

    private fun notifyChanges(account: String, before: RoomState, after: RoomState) {
        val orders = before.interests.associateBy { it.id }
        val ownerByOffer = after.offers.associate { it.id to it.penjualId }
        when (after.profiles.firstOrNull { it.id == account }?.peran) {
            Role.PENJUAL -> {
                after.interests.filter {
                    it.id !in orders && it.status == OrderStatus.MENUNGGU && ownerByOffer[it.offerId] == account
                }.forEach {
                    notifications.show("minat:${it.id}", "Minat baru", "Pembeli mengajukan minat pada panenmu.")
                }
                after.interests.filter { ownerByOffer[it.offerId] == account }.forEach {
                    val previous = orders[it.id]?.status ?: return@forEach
                    if (previous == OrderStatus.DITERIMA && it.status == OrderStatus.DIKIRIM)
                        notifications.show("dijemput:${it.id}", "Barang sudah dijemput", "Mitra sedang mengantar ke pembeli.")
                    if (previous == OrderStatus.DIKIRIM && it.status == OrderStatus.SELESAI)
                        notifications.show("selesai:${it.id}", "Pesanan sampai", "Mitra sudah mengantar barang ke pembeli.")
                    val ulasan = it.ulasan
                    if (ulasan != null && orders[it.id]?.ulasan == null)
                        notifications.show("ulasan:${it.id}", "Ulasan baru", "Pembeli memberi ${ulasan.bintangPenjual} bintang. Lihat di Akun.")
                }
            }
            Role.PEMBELI -> after.interests.filter { it.pembeliId == account }.forEach {
                val previous = orders[it.id]?.status ?: return@forEach
                when {
                    previous == OrderStatus.MENUNGGU && it.status in setOf(OrderStatus.DITERIMA, OrderStatus.DITOLAK) ->
                        notifications.show("tawaran:${it.id}", "Tawaran ${it.status.label.lowercase()}", "Lihat statusnya di Pesanan.")
                    previous == OrderStatus.DITERIMA && it.status == OrderStatus.DIKIRIM ->
                        notifications.show("dijemput:${it.id}", "Pesanan dalam perjalanan", "Mitra sudah menjemput barang dari penjual.")
                    previous == OrderStatus.DIKIRIM && it.status == OrderStatus.SELESAI ->
                        notifications.show("selesai:${it.id}", "Pesanan sudah sampai", "Cek barangnya. Ada masalah? Laporkan dari Pesanan.")
                }
            }
            Role.LOGISTIK -> {
                after.deliveries.filter { task ->
                    task.mitraId == account && before.deliveries.none { it.id == task.id && it.mitraId == account }
                }.forEach {
                    notifications.show("tugas:${it.id}", "Tugas pengiriman baru", "Buka Tugas untuk melihat ${it.kode}.")
                }
                val paidNow = after.interests.filter { it.dibayar && orders[it.id]?.dibayar == false }.map { it.id }.toSet()
                after.deliveries.filter { it.mitraId == account && it.interestId in paidNow }.forEach {
                    notifications.show("dibayar:${it.id}", "Siap dijemput", "Pembayaran ${it.kode} sudah dikonfirmasi penjual.")
                }
                after.deliveries.filter { it.mitraId == account }.forEach { task ->
                    val order = after.interests.firstOrNull { it.id == task.interestId } ?: return@forEach
                    val stars = order.ulasan?.bintangMitra ?: return@forEach
                    if (order.id in orders && orders[order.id]?.ulasan == null)
                        notifications.show("ulasan:${task.id}", "Ulasan baru", "Pembeli memberi $stars bintang untuk ${task.kode}.")
                }
            }
            Role.ADMIN -> after.interests.filter {
                it.kendala?.status == KendalaStatus.DILAPORKAN && it.kendala.id != orders[it.id]?.kendala?.id
            }.forEach {
                notifications.show("kendala:${it.kendala?.id}", "Kendala baru", "Buka Kendala untuk meninjau laporan.")
            }
            null -> Unit
        }
    }

    private data class PullResult(val before: RoomState, val after: RoomState, val baseline: Boolean, val sent: Int)
}
