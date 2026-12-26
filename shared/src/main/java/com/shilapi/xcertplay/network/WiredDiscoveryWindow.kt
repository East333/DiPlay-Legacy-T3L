package com.shilapi.xcertplay.network

/** One bounded announcement sequence per USB attachment, even on repeated availability. */
internal class WiredDiscoveryWindow {
    private val delaysMs = longArrayOf(0, 1_000, 4_000, 10_000, 22_000, 36_000)
    private var next = 0
    private var started: Long? = null
    @Volatile var pending = false
        private set

    @Synchronized fun arm(now: Long) {
        if (started != null || next >= delaysMs.size) return
        started = now
        pending = true
    }

    @Synchronized fun stop() {
        next = delaysMs.size
        pending = false
    }

    @Synchronized fun poll(now: Long): Int? {
        val origin = started ?: return null
        if (!pending || now - origin < delaysMs[next] * 1_000_000L) return null
        // Skip missed slots after a blocked USB write instead of bursting stale announcements.
        do { next++ } while (next < delaysMs.size && now - origin >= delaysMs[next] * 1_000_000L)
        pending = next < delaysMs.size
        return next
    }
}
