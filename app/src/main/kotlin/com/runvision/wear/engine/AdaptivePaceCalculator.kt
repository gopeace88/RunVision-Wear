// app/src/main/kotlin/com/runvision/wear/engine/AdaptivePaceCalculator.kt
package com.runvision.wear.engine

/**
 * Adaptive Pace Calculator
 *
 * Automatically switches between GPS and cadence-based pace calculation.
 * Uses GPS when available, falls back to cadence after timeout.
 */
class AdaptivePaceCalculator(
    private val strideLearner: StrideLengthLearner,
    private val smoother: PaceSmoother,
    private val stopDetector: StopDetector
) {

    private var hasGps: Boolean = false
    private var lastGpsTime: Long = 0
    private val windowedCalc = WindowedPaceCalculator()

    companion object {
        const val GPS_TIMEOUT_MS = 5000L  // 5 seconds
    }

    /**
     * Update with GPS distance data.
     * 순간 델타(1000/(Δ거리/Δ시간)) 대신 누적거리 시간윈도우 평균 사용 — 콜백 타이밍 노이즈에
     * robust하여 일정 주행 중 페이스 출렁임을 크게 줄인다. 이후 기존 PaceSmoother도 통과(2중).
     *
     * @param cumulativeMeters Cumulative distance in meters
     * @param timeMs Sample timestamp in milliseconds
     * @return Smoothed pace in seconds per km, or 0 if stopped
     */
    fun updateWithGpsDistance(cumulativeMeters: Double, timeMs: Long): Int {
        hasGps = true
        lastGpsTime = System.currentTimeMillis()
        stopDetector.updateDistanceChange()

        if (stopDetector.isStopped()) return 0

        val rawPace = windowedCalc.update(cumulativeMeters, timeMs)
        if (rawPace > 0) return smoother.addPace(rawPace)

        return smoother.getSmoothedPace()
    }

    /**
     * Update with cadence data (for non-GPS mode)
     *
     * @param cadence Steps per minute
     * @return Smoothed pace in seconds per km, or 0 if stopped
     */
    fun updateWithCadence(cadence: Int): Int {
        stopDetector.updateCadence(cadence)
        // Cadence > 0 means the runner is moving — keep the distance-change clock alive
        // so GPS dropout alone does not trigger the noDistanceChange stop condition.
        if (cadence > 0) stopDetector.updateDistanceChange()

        if (stopDetector.isStopped()) return 0

        val now = System.currentTimeMillis()
        if (hasGps && (now - lastGpsTime) < GPS_TIMEOUT_MS) {
            return smoother.getSmoothedPace()
        }

        hasGps = false

        if (cadence <= 0) return smoother.getSmoothedPace()

        val stride = strideLearner.getStrideLength(cadence)
        val speedMs = cadence * stride / 60.0f
        val rawPace = if (speedMs > 0) (1000.0 / speedMs).toInt() else 0

        return smoother.addPace(rawPace)
    }

    /**
     * Check if currently using GPS mode
     *
     * @return true if GPS data received within timeout
     */
    fun isGpsMode(): Boolean {
        val now = System.currentTimeMillis()
        return hasGps && (now - lastGpsTime) < GPS_TIMEOUT_MS
    }

    /**
     * Reset all state
     */
    fun reset() {
        hasGps = false
        lastGpsTime = 0
        windowedCalc.reset()
        smoother.reset()
        stopDetector.reset()
    }
}
