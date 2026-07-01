package com.runvision.wear.engine

import kotlin.math.roundToInt

/**
 * 누적거리 샘플을 시간윈도우(가장 오래된↔최신)로 평균해 페이스 산출.
 * watchOS PaceCalculator.swift 이식. 순간 델타가 아니라 윈도우 평균이라 콜백 타이밍 노이즈에 robust.
 * (실측: 8~9분/km 주행에서 순간계산 대비 출렁임 표준편차 57초→26초로 ~절반.)
 */
class WindowedPaceCalculator(
    private val windowSeconds: Double = 8.0
) {
    data class Sample(val timeMs: Long, val meters: Double)

    private val samples = ArrayDeque<Sample>()

    fun update(cumulativeMeters: Double, timeMs: Long): Int {
        samples.addLast(Sample(timeMs, cumulativeMeters))

        val cutoff = timeMs - (windowSeconds * 1000).toLong()
        while (samples.size > 2 && samples.first().timeMs < cutoff) {
            samples.removeFirst()
        }

        if (samples.size < 2) return 0

        val oldest = samples.first()
        val newest = samples.last()
        val dMeters = newest.meters - oldest.meters
        if (dMeters <= 0) return 0

        val dTime = (newest.timeMs - oldest.timeMs) / 1000.0
        if (dTime <= 0.0) return 0

        return (1000.0 / (dMeters / dTime)).roundToInt()
    }

    fun reset() = samples.clear()
}
