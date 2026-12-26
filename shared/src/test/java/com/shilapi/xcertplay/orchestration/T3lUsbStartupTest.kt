package com.shilapi.xcertplay.orchestration

import android.hardware.usb.UsbManager
import android.os.Handler
import android.os.Looper
import com.shilapi.xcertplay.transport.IphoneUsbBringupTest
import com.shilapi.xcertplay.transport.IphoneUsbHost
import com.shilapi.xcertplay.transport.IphoneUsbMatcher
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import java.time.Duration
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], manifest = Config.NONE, shadows = [IphoneUsbBringupTest.Manager::class])
class T3lUsbStartupTest {
    private val manager = Shadow.newInstanceOf(UsbManager::class.java)
    private val host = IphoneUsbHost(RuntimeEnvironment.getApplication(), manager,
        IphoneUsbMatcher.appleVendor(), conservativeUsb = true)
    private val jobs = java.util.ArrayDeque<Runnable>()
    private val ui = shadowOf(Looper.getMainLooper())
    private val events = mutableListOf<CarPlayStatus>()
    private val startup = T3lUsbStartup(host, manager, Executor { jobs.add(it) },
        Handler(Looper.getMainLooper()), { events.add(it) }, {}) { _, _ -> fail("Unexpected USB open") }

    @Test fun hungUsbWorkerCannotBlockDeadlineOrReopenAfterTimeout() {
        startup.start()
        startup.start()
        ui.idle()
        assertEquals(1, jobs.size)
        ui.idleFor(Duration.ofSeconds(16))
        assertTrue(events.single() is CarPlayStatus.Failed)
        jobs.removeFirst().run()
        ui.idleFor(Duration.ofSeconds(20))
        assertTrue(jobs.isEmpty())
        assertEquals(1, events.size)
    }

    @Test fun cancellationDiscardsAlreadyPostedDiscoveryResult() {
        startup.start()
        ui.idle()
        jobs.removeFirst().run()
        startup.cancel()
        ui.idleFor(Duration.ofSeconds(30))
        assertTrue(events.isEmpty())
        assertTrue(jobs.isEmpty())
    }

    @Test fun discoveryWaitsForWorkerAndPacesNextRead() {
        startup.start()
        ui.idleFor(Duration.ofSeconds(4))
        assertEquals(1, jobs.size)
        jobs.removeFirst().run()
        ui.idleFor(Duration.ofMillis(900))
        assertEquals(CarPlayStatus.WaitingForIphone, events.single())
        assertTrue(jobs.isEmpty())
        ui.idleFor(Duration.ofMillis(150))
        assertEquals(1, jobs.size)
        startup.cancel()
    }
}
