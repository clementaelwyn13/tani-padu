package org.umn.tanipadu.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.umn.tanipadu.data.forecast.PriceForecaster
import org.umn.tanipadu.data.forecast.PriceObservation
import org.umn.tanipadu.data.local.CacheValue
import org.umn.tanipadu.data.local.OfferDatabase
import org.umn.tanipadu.data.local.toEntity
import org.umn.tanipadu.data.remote.HargaApi
import org.umn.tanipadu.data.remote.InfoPanganApi
import org.umn.tanipadu.data.remote.PihpsApi

internal class HargaDataSource(private val db: OfferDatabase) {
    private val dao = db.harga()
    private val cache = db.tani()
    private val api = HargaApi()
    private val pihpsApi = PihpsApi()
    private val infoPanganApi = InfoPanganApi()
    private val lock = Mutex()
    val loading = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    val summaries = dao.observe().map { rows ->
        val byCommodity = rows.map { it.toPoint() }.groupBy { it.komoditasId }
        SampleData.commodities.mapNotNull { commodity ->
            val points = byCommodity[commodity.id].orEmpty()
            val firstActual = points.firstOrNull { it.sumber != PriceSource.DATA_AWAL }
            val latest = points.lastOrNull { it.sumber != PriceSource.DATA_AWAL } ?: points.lastOrNull()
                ?: return@mapNotNull null
            val visible = points.filter {
                it.tanggal >= latest.tanggal.minusDays(89) &&
                    (it.sumber != PriceSource.DATA_AWAL || firstActual == null || it.tanggal < firstActual.tanggal)
            }
            val model = if (firstActual == null) null else PriceForecaster.fit(
                visible.filter { it.hasSameBasis(latest) }.map { PriceObservation(it.tanggal, it.harga) },
            )
            PriceSummary(commodity, visible, model)
        }
    }

    suspend fun seed() = db.withTransaction {
        if (cache.value(CACHE, "seeded") == null) {
            dao.seed(SampleData.initialPrices(SampleData.today).map { it.toEntity() })
            cache.saveValue(CacheValue(CACHE, "seeded", "true"))
        }
    }

    suspend fun refresh() = lock.withLock {
        val today = SampleData.today
        val now = Instant.now()
        val lastAttempt = cache.value(CACHE, "percobaan")?.toLongOrNull()?.let(Instant::ofEpochMilli)
        if (cache.value(CACHE, "lengkap") == today.toString() ||
            (lastAttempt != null && now >= lastAttempt && now < lastAttempt.plus(1, ChronoUnit.HOURS))
        ) return@withLock

        loading.value = true
        try {
            val lastPihps = cache.value(CACHE, "pihps")?.let(LocalDate::parse)
            val pihpsFrom = lastPihps?.minusDays(3) ?: today.minusDays(HISTORY_DAYS)
            val pihps = runCatching { pihpsApi.fetch(pihpsFrom, today) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrDefault(emptyList())
            val lastInfoPangan = cache.value(CACHE, "infopangan")?.let(LocalDate::parse)
            val infoPangan = runCatching { infoPanganApi.fetch(lastInfoPangan?.minusDays(3) ?: today.minusDays(HISTORY_DAYS), today) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrDefault(emptyList())
            val bapanas = runCatching { api.fetch(today) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            val observations = pihps + infoPangan + bapanas?.observations.orEmpty()
            if (observations.isEmpty()) throw IllegalStateException()
            val pihpsLatest = pihps.maxOfOrNull { it.tanggal }
            val pihpsFresh = pihpsLatest != null && pihpsLatest >= today.minusDays(3)
            db.withTransaction {
                val stored = dao.since(observations.minOf { it.tanggal }.toString())
                    .associateBy { it.komoditasId to it.tanggal }
                val rows = observations.map { it.toEntity() }.filter { row ->
                    stored[row.komoditasId to row.tanggal]?.sumber != PriceSource.PRODUSEN.name ||
                        row.sumber == PriceSource.PRODUSEN.name
                }
                dao.upsert(rows)
                if (pihpsLatest != null) cache.saveValue(CacheValue(CACHE, "pihps", pihpsLatest.toString()))
                infoPangan.maxOfOrNull { it.tanggal }?.let { cache.saveValue(CacheValue(CACHE, "infopangan", it.toString())) }
                if (bapanas != null && pihps.isNotEmpty()) cache.saveValue(CacheValue(CACHE, "percobaan", now.toEpochMilli().toString()))
                if (bapanas?.complete == true && pihpsFresh && infoPangan.isNotEmpty()) cache.saveValue(CacheValue(CACHE, "lengkap", today.toString()))
            }
            error.value = if (bapanas == null || pihps.isEmpty() || infoPangan.isEmpty()) "Sebagian sumber harga belum bisa dimuat. Harga tersimpan tetap ditampilkan." else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            cache.saveValue(CacheValue(CACHE, "percobaan", now.toEpochMilli().toString()))
            error.value = "Panel Harga belum bisa dimuat. Harga tersimpan tetap ditampilkan."
        } finally {
            loading.value = false
        }
    }

    private companion object {
        const val CACHE = "bapanas"
        const val HISTORY_DAYS = 120L
    }
}
