package org.umn.tanipadu.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import org.umn.tanipadu.data.PricePoint
import org.umn.tanipadu.data.PriceSource

@Entity(tableName = "harga", primaryKeys = ["komoditasId", "tanggal"])
internal data class HargaEntity(
    val komoditasId: String,
    val tanggal: String,
    val harga: Int,
    val sumber: String,
    val namaPanel: String,
    val butirPerKg: Int,
) {
    fun toPoint() = PricePoint(komoditasId, LocalDate.parse(tanggal), harga, PriceSource.valueOf(sumber), namaPanel, butirPerKg)
}

internal fun PricePoint.toEntity() = HargaEntity(komoditasId, tanggal.toString(), harga, sumber.name, namaPanel, butirPerKg)

@Dao
internal interface HargaDao {
    @Query("SELECT * FROM harga ORDER BY tanggal")
    fun observe(): Flow<List<HargaEntity>>

    @Query("SELECT * FROM harga WHERE tanggal >= :since")
    suspend fun since(since: String): List<HargaEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seed(rows: List<HargaEntity>)

    @Upsert
    suspend fun upsert(rows: List<HargaEntity>)
}

internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS harga (
                komoditasId TEXT NOT NULL,
                tanggal TEXT NOT NULL,
                harga INTEGER NOT NULL,
                sumber TEXT NOT NULL,
                namaPanel TEXT NOT NULL,
                butirPerKg INTEGER NOT NULL,
                PRIMARY KEY (komoditasId, tanggal)
            )
            """.trimIndent(),
        )
    }
}
