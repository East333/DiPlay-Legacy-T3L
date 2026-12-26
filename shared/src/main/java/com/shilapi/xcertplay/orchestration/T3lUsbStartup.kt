package com.shilapi.xcertplay.orchestration

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Handler
import com.shilapi.xcertplay.transport.CarPlayUsbConfiguration
import com.shilapi.xcertplay.transport.IphoneUsbHost
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/** One manually initiated USB discovery. No parallel USB calls, including permission polling.
 * Deadlines run independently of the worker: they invalidate late responses, never reset the bus. */
internal class T3lUsbStartup(
    private val host: IphoneUsbHost,
    private val manager: UsbManager,
    private val worker: Executor,
    private val ui: Handler,
    private val status: (CarPlayStatus) -> Unit,
    private val diagnostic: (String) -> Unit,
    private val open: (UsbDevice, CarPlayUsbConfiguration) -> Unit,
) {
    private val cancelled = AtomicBoolean()
    private var started = false
    private var transitioned = false
    private var awaitingPermission: Int? = null
    private var timer: Runnable? = null

    fun cancel() {
        cancelled.set(true)
        ui.post { clearTimer() }
    }

    private fun clearTimer() {
        timer?.let { ui.removeCallbacks(it) }
        timer = null
    }

    private fun stop(reason: String) {
        if (cancelled.getAndSet(true)) return
        clearTimer()
        diagnostic("T3L stop: $reason")
        status(CarPlayStatus.Failed("T3L: $reason"))
    }

    private fun deadline(millis: Long, reason: String) {
        clearTimer()
        timer = Runnable { stop(reason) }.also { ui.postDelayed(it, millis) }
    }

    private fun later(ms: Long = 0, job: () -> Unit) {
        ui.postDelayed({ if (!cancelled.get()) job() }, ms)
    }

    private fun submit(job: () -> Unit) {
        if (cancelled.get()) return
        try {
            worker.execute {
                if (!cancelled.get()) try {
                    job()
                } catch (e: Exception) {
                    later { stop("USB service error (${e.javaClass.simpleName}).") }
                }
            }
        } catch (_: RejectedExecutionException) {
            later { stop("USB startup worker stopped.") }
        }
    }

    fun start() = later {
        if (!started) {
            started = true
            deadline(15_000, "No iPhone USB device detected.")
            discover(null)
        }
    }

    private fun discover(previous: UsbDevice?): Unit = submit {
        val found = host.discover().firstOrNull {
            previous == null || it.deviceId != previous.deviceId || it.deviceName != previous.deviceName
        }
        later {
            if (found == null) {
                if (previous == null) status(CarPlayStatus.WaitingForIphone)
                later(1000) { discover(previous) }
            } else {
                diagnostic("T3L USB node ready afterSwitch=$transitioned")
                awaitingPermission = found.deviceId
                deadline(45_000, "USB permission timed out.")
                request(found)
            }
        }
    }

    private fun request(device: UsbDevice): Unit = submit {
        val request = host.requestPermission(device)
        later {
            if (request is IphoneUsbHost.PermissionRequest.AlreadyGranted) inspect(device)
            else {
                status(CarPlayStatus.RequestingIphonePermission)
                later(1000) { checkGrant(device) }
            }
        }
    }

    // The grant broadcast can be lost on KitKat. Only the worker reads the actual grant.
    fun permission(result: IphoneUsbHost.PermissionResult) = later {
        if (result is IphoneUsbHost.PermissionResult.Denied && awaitingPermission == result.device.deviceId) {
            stop("USB permission was not granted.")
        }
    }

    private fun checkGrant(device: UsbDevice): Unit = submit {
        val granted = manager.hasPermission(device)
        later {
            if (granted) inspect(device) else later(1000) { checkGrant(device) }
        }
    }

    private fun inspect(device: UsbDevice) {
        awaitingPermission = null
        status(CarPlayStatus.SelectingConfiguration)
        diagnostic("T3L USB permission granted; settling before descriptor read")
        deadline(15_000, "Timed out reading USB descriptors.")
        later(900) {
            submit {
                val config = host.inspectOnce(device)
                later {
                    diagnostic("T3L descriptor config=${config?.id ?: "none"} afterSwitch=$transitioned")
                    when {
                        config != null -> {
                            clearTimer()
                            if (!cancelled.getAndSet(true)) open(device, config)
                        }
                        transitioned -> stop("iPhone still lacks CarPlay USB configuration after mode switch.")
                        else -> transition(device)
                    }
                }
            }
        }
    }

    private fun transition(previous: UsbDevice) {
        transitioned = true
        deadline(20_000, "Timed out waiting for iPhone USB re-enumeration.")
        // A single transition is necessary on a fresh plug. Let the prior descriptor fd settle.
        later(1200) {
            diagnostic("T3L one USB transition requested")
            submit {
                host.requestCarPlayReenumerationAsync(previous, Executor { if (!cancelled.get()) it.run() }) { result ->
                    later {
                        if (result is IphoneUsbHost.TransitionResult.ReenumerationRequested) {
                            status(CarPlayStatus.WaitingForReenumeration)
                            later(1600) { discover(previous) }
                        } else stop("USB CarPlay mode switch failed.")
                    }
                }
            }
        }
    }
}
