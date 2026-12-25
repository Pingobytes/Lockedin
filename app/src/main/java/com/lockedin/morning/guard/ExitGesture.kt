package com.lockedin.morning.guard

/** Both the visual timer and the pointer-up event can complete a hold. Only one may win. */
internal class ExitGesture {
    enum class Result {
        NONE,
        HINT,
        OPTIONS,
        PRIVATE,
    }

    private var handled = false
    private var lastTap: Long? = null
    var taps = 0
        private set

    fun down() {
        handled = false
    }

    fun held(): Result {
        if (handled) return Result.NONE
        handled = true
        taps = 0
        lastTap = null
        return Result.OPTIONS
    }

    fun up(start: Long, end: Long, privateAllowed: Boolean): Result {
        if (handled) return Result.NONE
        if (end - start >= HOLD) return held()
        handled = true
        if (!privateAllowed) return Result.HINT
        taps = if (lastTap?.let { end - it in 0L until 4000L } == true) taps + 1 else 1
        lastTap = end
        if (taps < 3) return Result.HINT
        taps = 0
        lastTap = null
        return Result.PRIVATE
    }

    companion object {
        const val HOLD = 2000L
    }
}
