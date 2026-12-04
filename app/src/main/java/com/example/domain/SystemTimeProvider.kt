package com.example.domain

class SystemTimeProvider : TimeProvider {
    override fun elapsedRealtimeMs(): Long = android.os.SystemClock.elapsedRealtime()
    override fun currentWallTimeMs(): Long = System.currentTimeMillis()
    override fun currentLocalDate(): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return sdf.format(java.util.Date(currentWallTimeMs()))
    }
    override fun currentZoneId(): String = java.util.TimeZone.getDefault().id
    override fun bootSessionId(): String {
        val approxBootEpochSec = (currentWallTimeMs() - elapsedRealtimeMs()) / 10_000L
        return "boot_$approxBootEpochSec"
    }
}
