package org.umn.tanipadu.data.forecast

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceForecasterTest {
    private val start = LocalDate.of(2026, 1, 1)

    @Test
    fun linearGrowthContinuesAcrossCalendarGaps() {
        val points = (0..20).filter { it % 4 != 0 }
            .map { PriceObservation(start.plusDays(it.toLong()), 10_000 + 100 * it) }
        val forecast = checkNotNull(PriceForecaster.fit(points))
        val week = forecast.daysAhead(7)
        val month = forecast.daysAhead(30)
        assertEquals(points.last().price + 700, week.price)
        assertEquals(points.last().price + 3_000, month.price)
        assertTrue(week.lower <= week.price && week.price <= week.upper)
        assertEquals(0.0, forecast.mape, 0.00001)
    }

    @Test
    fun constantPricesStayConstant() {
        val points = (0L..13L).map { PriceObservation(start.plusDays(it), 12_500) }
        val forecast = checkNotNull(PriceForecaster.fit(points))
        assertEquals(12_500, forecast.daysAhead(7).price)
        assertEquals(12_500, forecast.daysAhead(30).price)
    }

    @Test
    fun insufficientHistoryHasNoForecast() {
        val points = (0L..12L).map { PriceObservation(start.plusDays(it), 12_500) }
        assertNull(PriceForecaster.fit(points))
    }
}
