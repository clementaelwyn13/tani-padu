package org.umn.tanipadu.data.forecast

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PriceObservation(val date: LocalDate, val price: Int)

data class ForecastPoint(val date: LocalDate, val price: Int, val lower: Int, val upper: Int)

class PriceForecast internal constructor(
    val model: String,
    val mape: Double,
    private val lastDate: LocalDate,
    private val residualRmse: Double,
    private val validationHorizon: Double,
    private val predict: (Double) -> Double,
) {
    fun daysAhead(days: Int): ForecastPoint {
        require(days in 1..30)
        val estimate = predict(days.toDouble()).coerceAtLeast(1.0)
        val margin = 1.96 * residualRmse * sqrt(days / validationHorizon).coerceAtLeast(1.0)
        return ForecastPoint(
            lastDate.plusDays(days.toLong()),
            estimate.roundToInt(),
            (estimate - margin).coerceAtLeast(1.0).roundToInt(),
            (estimate + margin).roundToInt(),
        )
    }

    fun onDate(date: LocalDate): ForecastPoint? =
        ChronoUnit.DAYS.between(lastDate, date).takeIf { it in 1L..30L }?.let { daysAhead(it.toInt()) }
}

object PriceForecaster {
    private val smoothing = (1..9).map { it / 10.0 }
    private val damping = listOf(1.0, 0.95, 0.9, 0.8)

    fun fit(history: List<PriceObservation>): PriceForecast? {
        val series = history.filter { it.price > 0 }.distinctBy { it.date }.sortedBy { it.date }
        if (series.size < 14) return null

        val lastDate = series.last().date
        val points = series.map { Point(ChronoUnit.DAYS.between(lastDate, it.date).toDouble(), it.price.toDouble()) }
        val validationSize = (points.size / 5).coerceIn(4, 14)
        val train = points.dropLast(validationSize)
        val validation = points.takeLast(validationSize)
        val candidates = buildList {
            add(Candidate("Regresi linear", ::regression))
            for (alpha in smoothing) {
                for (beta in smoothing) {
                    for (phi in damping) {
                        add(Candidate(if (phi < 1.0) "Holt teredam" else "Holt") { data -> holt(data, alpha, beta, phi) })
                    }
                }
            }
        }
        val best = candidates.map { candidate ->
            val fitted = candidate.fit(train)
            val residuals = validation.map { it.price - fitted(it.day).coerceAtLeast(1.0) }
            val rmse = sqrt(residuals.map { it * it }.average())
            val mape = residuals.zip(validation).map { (error, point) -> abs(error) / point.price }.average() * 100
            Score(candidate, rmse, mape)
        }.minBy { it.rmse }

        val horizon = validation.map { it.day - train.last().day }.average()
        return PriceForecast(best.candidate.name, best.mape, lastDate, best.rmse, horizon, best.candidate.fit(points))
    }

    private fun regression(points: List<Point>): (Double) -> Double {
        val meanDay = points.map { it.day }.average()
        val meanPrice = points.map { it.price }.average()
        val variance = points.sumOf { (it.day - meanDay) * (it.day - meanDay) }
        val slope = points.sumOf { (it.day - meanDay) * (it.price - meanPrice) } / variance
        return { day -> meanPrice + slope * (day - meanDay) }
    }

    private fun holt(points: List<Point>, alpha: Double, beta: Double, phi: Double): (Double) -> Double {
        var previous = points.first()
        var level = previous.price
        var trend = (points[1].price - level) / (points[1].day - previous.day)
        fun reach(ahead: Double) = if (phi >= 1.0 || ahead <= 0) ahead else phi * (1 - phi.pow(ahead)) / (1 - phi)
        for (point in points.drop(1)) {
            val elapsed = point.day - previous.day
            val nextLevel = alpha * point.price + (1 - alpha) * (level + reach(elapsed) * trend)
            trend = beta * (nextLevel - level) / elapsed + (1 - beta) * phi.pow(elapsed) * trend
            level = nextLevel
            previous = point
        }
        return { day -> level + reach(day - previous.day) * trend }
    }

    private data class Point(val day: Double, val price: Double)
    private data class Candidate(val name: String, val fit: (List<Point>) -> (Double) -> Double)
    private data class Score(val candidate: Candidate, val rmse: Double, val mape: Double)
}
