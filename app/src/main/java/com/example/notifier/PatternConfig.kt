package com.example.notifier

/** Validation shared by the editor, listener and unit tests. */
data class PatternConfig(val timings: LongArray, val amplitudes: IntArray) {
    companion object {
        const val DEFAULT_PATTERN = "0,400,100,400,100,400"
        const val DEFAULT_REPEATS = 2
        const val DEFAULT_STRENGTH = 0

        fun parse(text: String, repeats: Int, strength: Int = DEFAULT_STRENGTH): PatternConfig {
            require(repeats in 1..10) { "error_repeat" }
            require(strength in 0..255) { "error_strength" }
            val amplitude = if (strength == 0) -1 else strength
            val parts = text.split(',')
            require(parts.size in 2..32) { "error_segments" }
            val base = parts.map {
                val duration = it.trim().toLongOrNull()
                require(duration != null && duration in 0L..10_000L) {
                    "error_duration"
                }
                duration
            }
            require(base.indices.any { it % 2 == 1 && base[it] > 0 }) {
                "error_pulse"
            }
            require(base.sum() * repeats <= 30_000L) { "error_total" }
            // Explicit amplitudes keep pauses and pulses correct for odd-length patterns too.
            return PatternConfig(
                LongArray(base.size * repeats) { base[it % base.size] },
                IntArray(base.size * repeats) { if ((it % base.size) % 2 == 0) 0 else amplitude }
            )
        }
    }
}

/** Only transient signatures; notification text is never persisted. */
class NotificationGate {
    private val signatures = LinkedHashMap<String, Int>()

    fun changed(key: String, signature: Int, onlyAlertOnce: Boolean): Boolean {
        val previous = signatures.put(key, signature)
        if (signatures.size > 512) signatures.remove(signatures.keys.first())
        return previous == null || (!onlyAlertOnce && previous != signature)
    }

    fun remove(key: String) { signatures.remove(key) }
    fun clear() { signatures.clear() }
}
