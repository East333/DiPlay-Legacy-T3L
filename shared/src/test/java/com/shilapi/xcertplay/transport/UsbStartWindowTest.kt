package com.shilapi.xcertplay.transport

import com.shilapi.xcertplay.transport.UsbStartWindow.Action.*
import org.junit.Assert.assertEquals
import org.junit.Test

class UsbStartWindowTest {
    @Test fun availabilityWaitsForCompleteWrite() {
        val w = UsbStartWindow()
        assertEquals(PROBE, w.step(0,true,false,false))
        assertEquals(WAIT, w.step(200,true,false,false))
        assertEquals(PROBE, w.step(1200,true,false,false))
        assertEquals(START, w.step(1500,true,true,false))
        assertEquals(WAIT, w.step(9000,true,true,false))
    }
    @Test fun nakUntilSessionIsBoundedAndRecoveryOnlyOnce() {
        val w = UsbStartWindow()
        assertEquals(START, w.step(6000,true,false,false))
        assertEquals(WAIT, w.step(6500,true,true,false))
        assertEquals(RESTART, w.step(15000,true,true,false))
        assertEquals(WAIT, w.step(30000,true,true,false))
    }
    @Test fun noRepeatOnceTcpConnected() {
        val w = UsbStartWindow()
        assertEquals(START, w.step(6000,true,false,false))
        assertEquals(WAIT, w.step(9000,true,true,true))
        assertEquals(WAIT, w.step(12000,true,true,false))
    }
    @Test fun noAvailabilityRetainsGracePeriod() {
        val w = UsbStartWindow()
        assertEquals(WAIT, w.step(200,false,true,false))
        assertEquals(START, w.step(2500,false,true,false))
    }
}
