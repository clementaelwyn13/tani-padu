package org.umn.tanipadu.data.local

import androidx.room.withTransaction
import org.umn.tanipadu.data.remote.RecordKey
import org.umn.tanipadu.data.remote.SyncRecord
import org.umn.tanipadu.data.remote.Table
import org.umn.tanipadu.data.remote.remoteJson

internal class TaniLocalDataSource(private val db: OfferDatabase) {
    private val dao = db.tani()

    fun observe(account: String) = dao.observe(account)
    fun observePending(account: String) = dao.observePending(account)
    fun observeValue(account: String, key: String) = dao.observeValue(account, key)

    suspend fun <T> transaction(block: suspend () -> T): T = db.withTransaction { block() }

    suspend fun records(account: String): List<SyncRecord> = dao.records(account).map {
        remoteJson.decodeFromString<SyncRecord>(it.snapshot)
    }

    suspend fun pending(account: String) = dao.pending(account)
    suspend fun enqueue(rows: List<PendingOp>) = dao.enqueue(rows)
    suspend fun update(rows: List<PendingOp>) = dao.update(rows)
    suspend fun finish(account: String, batch: String) = dao.finish(account, batch)
    suspend fun clearPending(account: String) = dao.clearPending(account)
    suspend fun value(account: String, key: String) = dao.value(account, key)
    suspend fun value(account: String, key: String, value: String) = dao.saveValue(CacheValue(account, key, value))
    suspend fun clearValue(account: String, key: String) = dao.clearValue(account, key)

    suspend fun save(account: String, row: SyncRecord) {
        val data = remoteJson.encodeToString(SyncRecord.serializer(), row)
        when (row.table) {
            Table.OFFER -> dao.save(OfferEntity(account, row.id, data))
            Table.PROFILE -> dao.save(ProfileEntity(account, row.id, data))
            Table.ORDER -> dao.save(OrderEntity(account, row.id, data))
            Table.DELIVERY -> dao.save(DeliveryEntity(account, row.id, data))
            Table.CASE -> dao.save(CaseEntity(account, row.id, data))
            Table.ACTIVITY -> dao.save(ActivityEntity(account, row.id, data))
        }
    }

    suspend fun remove(account: String, key: RecordKey) {
        when (key.table) {
            Table.OFFER -> dao.removeOffer(account, key.id)
            Table.PROFILE -> dao.removeProfile(account, key.id)
            Table.ORDER -> dao.removeOrder(account, key.id)
            Table.DELIVERY -> dao.removeDelivery(account, key.id)
            Table.CASE -> dao.removeCase(account, key.id)
            Table.ACTIVITY -> dao.removeActivity(account, key.id)
        }
    }
}
