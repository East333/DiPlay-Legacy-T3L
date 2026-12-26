package com.shilapi.xcertplay.transport

/** T3L startup only. Some phones NAK all writes until StartSession, so never wait indefinitely. */
internal class UsbStartWindow {
    enum class Action { WAIT, PROBE, START, RESTART }
    private var sentAt: Long? = null
    private var waitingForRecovery = false
    private var nextProbe = 0L

    fun step(ms: Long, available: Boolean, ready: Boolean, accepted: Boolean): Action {
        val first = sentAt
        if (first != null) {
            if (accepted) waitingForRecovery = false
            if (waitingForRecovery && ready && ms - first >= 2_500L) {
                waitingForRecovery = false
                return Action.RESTART
            }
            return Action.WAIT
        }
        if (!ready && ms < 6_000L) {
            if (ms < nextProbe) return Action.WAIT
            nextProbe = ms + 950L
            return Action.PROBE
        }
        if (!available && ms < 2_500L) return Action.WAIT
        sentAt = ms
        waitingForRecovery = !ready
        return Action.START
    }
}
