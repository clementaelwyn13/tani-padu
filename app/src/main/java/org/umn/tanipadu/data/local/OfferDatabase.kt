package org.umn.tanipadu.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.DatabaseView
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update

@Entity(tableName = "penawaran", primaryKeys = ["account", "id"])
internal data class OfferEntity(val account: String, val id: String, val snapshot: String)

@Entity(tableName = "profiles", primaryKeys = ["account", "id"])
internal data class ProfileEntity(val account: String, val id: String, val snapshot: String)

@Entity(tableName = "pesanan", primaryKeys = ["account", "id"])
internal data class OrderEntity(val account: String, val id: String, val snapshot: String)

@Entity(tableName = "pengiriman", primaryKeys = ["account", "id"])
internal data class DeliveryEntity(val account: String, val id: String, val snapshot: String)

@Entity(tableName = "kendala", primaryKeys = ["account", "id"])
internal data class CaseEntity(val account: String, val id: String, val snapshot: String)

@Entity(tableName = "aktivitas", primaryKeys = ["account", "id"])
internal data class ActivityEntity(val account: String, val id: String, val snapshot: String)

@DatabaseView(
    """
    SELECT account, id, snapshot, 'penawaran' AS entity FROM penawaran
    UNION ALL
    SELECT account, id, snapshot, 'profiles' AS entity FROM profiles
    UNION ALL
    SELECT account, id, snapshot, 'pesanan' AS entity FROM pesanan
    UNION ALL
    SELECT account, id, snapshot, 'pengiriman' AS entity FROM pengiriman
    UNION ALL
    SELECT account, id, snapshot, 'kendala' AS entity FROM kendala
    UNION ALL
    SELECT account, id, snapshot, 'aktivitas' AS entity FROM aktivitas
    """,
    viewName = "tani_records",
)
internal data class LocalRecord(val account: String, val id: String, val snapshot: String, val entity: String)

@Entity(tableName = "pending_ops", indices = [Index(value = ["account", "sequence"]), Index(value = ["account", "batchId"])])
internal data class PendingOp(
    @PrimaryKey(autoGenerate = true) val sequence: Long = 0,
    val id: String,
    val account: String,
    val batchId: String,
    val entity: String,
    val entityId: String,
    val op: String,
    val payload: String,
    val createdAt: Long,
    val attempt: Int = 0,
    val lastError: String? = null,
    val failed: Boolean = false,
)

@Entity(tableName = "cache_values", primaryKeys = ["account", "key"])
internal data class CacheValue(val account: String, val key: String, val value: String)

@Dao
internal interface TaniDao {
    @Query("SELECT * FROM tani_records WHERE account = :account ORDER BY id")
    fun observe(account: String): kotlinx.coroutines.flow.Flow<List<LocalRecord>>

    @Query("SELECT * FROM tani_records WHERE account = :account ORDER BY id")
    suspend fun records(account: String): List<LocalRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(row: OfferEntity)

    @Query("DELETE FROM penawaran WHERE account = :account AND id = :id")
    suspend fun removeOffer(account: String, id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(row: ProfileEntity)

    @Query("DELETE FROM profiles WHERE account = :account AND id = :id")
    suspend fun removeProfile(account: String, id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(row: OrderEntity)

    @Query("DELETE FROM pesanan WHERE account = :account AND id = :id")
    suspend fun removeOrder(account: String, id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(row: DeliveryEntity)

    @Query("DELETE FROM pengiriman WHERE account = :account AND id = :id")
    suspend fun removeDelivery(account: String, id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(row: CaseEntity)

    @Query("DELETE FROM kendala WHERE account = :account AND id = :id")
    suspend fun removeCase(account: String, id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(row: ActivityEntity)

    @Query("DELETE FROM aktivitas WHERE account = :account AND id = :id")
    suspend fun removeActivity(account: String, id: String)

    @Query("SELECT * FROM pending_ops WHERE account = :account AND failed = 0 ORDER BY sequence")
    fun observePending(account: String): kotlinx.coroutines.flow.Flow<List<PendingOp>>

    @Query("SELECT * FROM pending_ops WHERE account = :account AND failed = 0 ORDER BY sequence")
    suspend fun pending(account: String): List<PendingOp>

    @Insert
    suspend fun enqueue(rows: List<PendingOp>)

    @Update
    suspend fun update(rows: List<PendingOp>)

    @Query("DELETE FROM pending_ops WHERE account = :account AND batchId = :batch")
    suspend fun finish(account: String, batch: String)

    @Query("DELETE FROM pending_ops WHERE account = :account")
    suspend fun clearPending(account: String)

    @Query("SELECT value FROM cache_values WHERE account = :account AND `key` = :key")
    suspend fun value(account: String, key: String): String?

    @Query("SELECT * FROM cache_values WHERE account = :account AND `key` = :key")
    fun observeValue(account: String, key: String): kotlinx.coroutines.flow.Flow<CacheValue?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveValue(row: CacheValue)

    @Query("DELETE FROM cache_values WHERE account = :account AND `key` = :key")
    suspend fun clearValue(account: String, key: String)
}

@Database(
    entities = [OfferEntity::class, ProfileEntity::class, OrderEntity::class, DeliveryEntity::class,
        CaseEntity::class, ActivityEntity::class, PendingOp::class, CacheValue::class, HargaEntity::class],
    views = [LocalRecord::class],
    version = 3,
    exportSchema = false,
)
internal abstract class OfferDatabase : RoomDatabase() {
    abstract fun tani(): TaniDao
    abstract fun harga(): HargaDao
}
