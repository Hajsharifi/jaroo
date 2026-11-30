package ir.jaroo.service

/** Decides whether a running scan should pause based on battery state. */
object BatteryGuard {

    const val MIN_LEVEL_PERCENT = 15

    fun shouldPause(levelPercent: Int, charging: Boolean): Boolean {
        if (charging) return false
        return levelPercent < MIN_LEVEL_PERCENT
    }
}