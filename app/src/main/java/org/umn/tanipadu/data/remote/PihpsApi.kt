package org.umn.tanipadu.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import org.umn.tanipadu.data.PricePoint
import org.umn.tanipadu.data.PriceSource
import kotlin.math.roundToInt

internal class PihpsApi {
    private val client = HttpClient(Android) {
        expectSuccess = true
        install(HttpTimeout) { requestTimeoutMillis = 60_000 }
        install(ContentNegotiation) { json(remoteJson) }
    }

    suspend fun fetch(from: LocalDate, to: LocalDate): List<PricePoint> {
        val response = client.get("https://www.bi.go.id/hargapangan/WebSite/TabelHarga/GetGridDataDaerah") {
            parameter("price_type_id", 1)
            parameter("comcat_id", "")
            parameter("province_id", "")
            parameter("regency_id", "")
            parameter("market_id", "")
            parameter("tipe_laporan", 1)
            parameter("start_date", from.toString())
            parameter("end_date", to.toString())
        }.body<PihpsResponse>()
        return response.data.flatMap { row -> row.points() }
    }

    private fun JsonObject.points(): List<PricePoint> {
        val name = (this["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val level = (this["level"] as? JsonPrimitive)?.intOrNull
        val mapping = mappings.firstOrNull { it.name.equals(name, ignoreCase = true) && it.level == level } ?: return emptyList()
        return entries.mapNotNull { (key, value) ->
            val date = runCatching { LocalDate.parse(key, dateFormat) }.getOrNull() ?: return@mapNotNull null
            val raw = (value as? JsonPrimitive)?.contentOrNull?.replace(",", "")?.replace(".", "")?.trim()
            val amount = raw?.toDoubleOrNull()?.takeIf { it in 1.0..1_000_000.0 } ?: return@mapNotNull null
            val price = (amount * HargaApi.CONSUMER_FACTOR / mapping.butirPerKg).roundToInt().takeIf { it > 0 } ?: return@mapNotNull null
            PricePoint(mapping.id, date, price, PriceSource.PIHPS, name, mapping.butirPerKg)
        }
    }

    private data class Mapping(val id: String, val name: String, val level: Int, val butirPerKg: Int = 1)

    companion object {
        val commodityIds = setOf("beras", "cabai", "bawang", "telur")
        private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu")
        private val mappings = listOf(
            Mapping("beras", "Beras", 1),
            Mapping("cabai", "Cabai Merah Keriting", 2),
            Mapping("bawang", "Bawang Merah", 1),
            Mapping("telur", "Telur Ayam Ras Segar", 2, 16),
        )
    }
}

@Serializable
private data class PihpsResponse(val data: List<JsonObject> = emptyList())
