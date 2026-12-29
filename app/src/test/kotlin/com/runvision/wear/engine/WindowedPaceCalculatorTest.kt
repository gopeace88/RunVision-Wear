package com.runvision.wear.engine

import org.junit.Assert.*
import org.junit.Test

class WindowedPaceCalculatorTest {

    @Test
    fun `first sample returns 0`() {
        val c = WindowedPaceCalculator()
        assertEquals(0, c.update(0.0, 0L))
    }

    @Test
    fun `typical pace over window`() {
        val c = WindowedPaceCalculator()
        c.update(0.0, 0L)
        // 100m in 30s → 3.33 m/s → 300 s/km
        assertEquals(300, c.update(100.0, 30000L))
    }

    @Test
    fun `zero distance delta returns 0`() {
        val c = WindowedPaceCalculator()
        c.update(500.0, 0L)
        assertEquals(0, c.update(500.0, 1000L))
    }

    @Test
    fun `negative distance delta returns 0`() {
        val c = WindowedPaceCalculator()
        c.update(500.0, 10000L)
        assertEquals(0, c.update(400.0, 11000L))
    }

    @Test
    fun `same timestamp returns 0`() {
        val c = WindowedPaceCalculator()
        c.update(500.0, 10000L)
        assertEquals(0, c.update(600.0, 10000L))
    }

    @Test
    fun `rolling window smooths noisy sample`() {
        // 8초 윈도우: 안정 3 m/s 확립 후 1m/1s(순간 1000s/km) 노이즈가 들어와도
        // 윈도우 전체(누적)로 계산하면 실제 페이스 근처를 유지 (순간계산 대비 robust).
        val c = WindowedPaceCalculator(windowSeconds = 20.0)
        c.update(0.0, 0L)
        c.update(30.0, 10000L)          // 10s간 30m → 3 m/s
        val p = c.update(31.0, 11000L)  // 노이즈 1m/1s. 윈도우: 31m/11s ≈ 2.82 m/s → ~355 s/km
        assertTrue("Expected ~355 (윈도우 평활), got $p", p in 340..370)
    }
}
