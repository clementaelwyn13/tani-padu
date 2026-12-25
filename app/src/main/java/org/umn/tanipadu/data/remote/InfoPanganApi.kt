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
import kotlinx.serialization.Serializable
import org.umn.tanipadu.data.PricePoint
import org.umn.tanipadu.data.PriceSource
import kotlin.math.roundToInt

internal class InfoPanganApi {
    private val client = HttpClient(Android) {
        expectSuccess = true
        install(HttpTimeout) { requestTimeoutMillis = 30_000 }
        install(ContentNegotiation) { json(remoteJson) }
    }

    suspend fun fetch(from: LocalDate, to: LocalDate): List<PricePoint> = mappings.flatMap { mapping ->
        val response = client.get("https://infopangan.jakarta.go.id/api2/v1/public/master-data/commodity/transaction/daily") {
            parameter("commodityId", mapping.commodityId)
            parameter("startDate", from.toString())
            parameter("endDate", to.toString())
        }.body<InfoPanganResponse>()
        response.data?.data.orEmpty().mapNotNull { row ->
            val date = runCatching { LocalDate.parse(row.time.take(10)) }.getOrNull() ?: return@mapNotNull null
            val amount = row.value?.takeIf { it in 1.0..1_000_000.0 } ?: return@mapNotNull null
            val price = (amount * HargaApi.CONSUMER_FACTOR).roundToInt().takeIf { it > 0 } ?: return@mapNotNull null
            PricePoint(mapping.id, date, price, PriceSource.INFO_PANGAN, mapping.name)
        }
    }

    private data class Mapping(val id: String, val commodityId: Int, val name: String)

    companion object {
        private val mappings = listOf(Mapping("tomat", 22, "Tomat Buah"))
    }
}

@Serializable
private data class InfoPanganResponse(val data: InfoPanganData? = null)

@Serializable
private data class InfoPanganData(val data: List<InfoPanganRow> = emptyList())

@Serializable
private data class InfoPanganRow(val value: Double? = null, val time: String = "")
