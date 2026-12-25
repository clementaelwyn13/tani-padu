package org.umn.tanipadu.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import org.umn.tanipadu.data.PricePoint
import org.umn.tanipadu.data.PriceSource
import kotlin.math.roundToInt

internal val remoteJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal class HargaApi {
    private val client = HttpClient(Android) {
        expectSuccess = true
        install(HttpTimeout) { requestTimeoutMillis = 10_000 }
        install(ContentNegotiation) { json(remoteJson) }
    }

    suspend fun fetch(today: LocalDate): HargaFetch = coroutineScope {
        val producer = async { fetchLevel(1) }
        val consumer = async { fetchLevel(3) }
        val producers = producer.await()
        val consumers = consumer.await()
        val observations = mappings.flatMap { mapping ->
            observations(mapping.id, mapping.producer, producers.orEmpty(), PriceSource.PRODUSEN, today) +
                observations(mapping.id, mapping.consumer, consumers.orEmpty(), PriceSource.KONSUMEN, today)
        }.groupBy { it.komoditasId to it.tanggal }.values.map { it.first() }
        if (observations.isEmpty()) throw IOException("Panel Harga tidak memberikan harga yang dapat digunakan.")
        val current = observations.filter { it.tanggal == today }.map { it.komoditasId }.toSet()
        HargaFetch(observations, producers != null && consumers != null && mappings.all { it.id in current })
    }

    private suspend fun fetchLevel(level: Int): List<PanelPrice>? = try {
        val response = client.get("https://api-panelhargav2.badanpangan.go.id/api/front/harga-pangan-informasi") {
            parameter("province_id", "")
            parameter("city_id", "")
            parameter("level_harga_id", level)
        }.body<PanelResponse>()
        response.data?.takeIf { it.isNotEmpty() && response.status?.contentOrNull != "false" }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun observations(
        id: String,
        aliases: List<String>,
        entries: List<PanelPrice>,
        source: PriceSource,
        today: LocalDate,
    ): List<PricePoint> {
        val rows = aliases.flatMap { alias ->
            entries.filter { it.name.normalized() == alias || it.name.normalized().startsWith("$alias ") }
        }.distinctBy { it.name }
        fun price(row: PanelPrice, value: JsonPrimitive?, date: LocalDate): PricePoint? {
            val amount = value?.price() ?: return null
            val unit = row.satuan.normalized()
            val divisor = when {
                unit.contains("kg") || unit.contains("kilogram") -> if (id == "telur") 16 else 1
                id == "telur" && (unit.contains("butir") || unit.contains("btr")) -> 1
                else -> return null
            }
            val factor = if (source == PriceSource.KONSUMEN) CONSUMER_FACTOR else 1.0
            val price = (amount * factor / divisor).roundToInt().takeIf { it > 0 } ?: return null
            return PricePoint(id, date, price, source, row.name.trim(), divisor)
        }
        val latest = rows.firstNotNullOfOrNull { price(it, it.today, today) }
        val previous = rows.firstNotNullOfOrNull { row ->
            val date = row.yesterdayDate?.toDate()?.takeIf { it < today && it >= today.minusDays(90) }
            date?.let { price(row, row.yesterday, it) }
        }
        return listOfNotNull(latest, previous)
    }

    private fun JsonPrimitive.price(): Double? {
        val raw = contentOrNull?.trim().orEmpty()
        val amount = when {
            !isString -> doubleOrNull
            raw.matches(Regex("\\d{1,3}(\\.\\d{3})+(,\\d+)?")) -> raw.replace(".", "").replace(',', '.').toDoubleOrNull()
            raw.matches(Regex("\\d{1,3}(,\\d{3})+(\\.\\d+)?")) -> raw.replace(",", "").toDoubleOrNull()
            else -> raw.replace(',', '.').toDoubleOrNull()
        }
        return amount?.takeIf { it.isFinite() && it in 1.0..1_000_000.0 }
    }

    private fun String.toDate(): LocalDate? {
        return runCatching { LocalDate.parse(take(10)) }.getOrNull()
            ?: runCatching { LocalDate.parse(take(10), DateTimeFormatter.ofPattern("dd-MM-uuuu")) }.getOrNull()
    }

    private fun String.normalized() = lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()

    private data class Mapping(val id: String, val producer: List<String>, val consumer: List<String>)

    companion object {
        const val CONSUMER_FACTOR = 0.80

        private val mappings = listOf(
            Mapping("jagung", listOf("jagung pipilan kering", "jagung pipilan"), listOf("jagung tk peternak", "jagung tingkat peternak")),
        )
    }
}

internal data class HargaFetch(val observations: List<PricePoint>, val complete: Boolean)

@Serializable
private data class PanelResponse(val status: JsonPrimitive? = null, val data: List<PanelPrice>? = null)

@Serializable
private data class PanelPrice(
    val name: String = "",
    val satuan: String = "",
    val today: JsonPrimitive? = null,
    val yesterday: JsonPrimitive? = null,
    @SerialName("yesterday_date") val yesterdayDate: String? = null,
)
