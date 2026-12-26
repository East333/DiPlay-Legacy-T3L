package com.shilapi.xcertplay.network

import org.junit.Assert.*
import org.junit.Test

class WiredDiscoveryWindowTest {
    @Test fun boundedEvenIfAvailabilityRepeats() {
        val w = WiredDiscoveryWindow()
        assertNull(w.poll(0))
        w.arm(0)
        assertEquals(1, w.poll(0))
        w.arm(250_000_000)
        assertNull(w.poll(999_999_999))
        assertEquals(2, w.poll(1_000_000_000))
        assertEquals(5, w.poll(25_000_000_000))
        assertNull(w.poll(25_000_000_001))
        assertEquals(6, w.poll(36_000_000_000))
        w.arm(40_000_000_000)
        assertFalse(w.pending)
        assertNull(w.poll(90_000_000_000))
    }

    @Test fun acceptedBeforeOrDuringDiscoveryStopsAnnouncements() {
        for (early in listOf(true, false)) {
            val w = WiredDiscoveryWindow()
            if (!early) w.arm(0)
            w.stop()
            w.arm(1)
            assertFalse(w.pending)
            assertNull(w.poll(10_000_000_000))
        }
    }
}
