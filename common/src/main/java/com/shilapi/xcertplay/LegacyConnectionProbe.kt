package com.shilapi.xcertplay

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import java.io.File
import javax.net.ssl.SSLContext

/** Read-only diagnostic: never logs identities, network addresses, credentials or USB serials. */
internal object LegacyConnectionProbe {
    fun report(context: Context): String = buildString {
        appendLine("Android API=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE}")
        appendLine(runCatching {
            val provider = org.conscrypt.Conscrypt.newProvider()
            val ssl = SSLContext.getInstance("TLS", provider).apply { init(null, null, null) }
            val engine = ssl.createSSLEngine()
            "Bundled Conscrypt provider=${provider.name} supported=${engine.supportedProtocols.joinToString()} enabled=${engine.enabledProtocols.joinToString()}"
        }.getOrElse { "Bundled Conscrypt unavailable=${it.javaClass.simpleName}: ${it.message?.take(80)}" })
        for (name in listOf("TLSv1.2", "TLS")) {
            appendLine(runCatching {
                val ssl = SSLContext.getInstance(name).apply { init(null, null, null) }
                val engine = ssl.createSSLEngine()
                "TLS context=$name provider=${ssl.provider.name} supported=${engine.supportedProtocols.joinToString()} enabled=${engine.enabledProtocols.joinToString()}"
            }.getOrElse { "TLS context=$name unavailable=${it.javaClass.simpleName}" })
        }
        appendLine(runCatching {
            val usb = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            val descriptions = usb?.deviceList?.values?.map { device ->
                "vid=${device.vendorId} pid=${device.productId} class=${device.deviceClass} " +
                    "interfaces=${device.interfaceCount} permission=${usb.hasPermission(device)}"
            }.orEmpty()
            "USB Host feature=${context.packageManager.hasSystemFeature("android.hardware.usb.host")} service=${usb != null} devices=${descriptions.size}" +
                if (descriptions.isEmpty()) "" else " [${descriptions.joinToString(" | ")}]"
        }.getOrElse { "USB Host probe failed=${it.javaClass.simpleName}" })
        appendLine(runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val apState = wifi?.let {
                runCatching { it.javaClass.getMethod("getWifiApState").invoke(it) as? Int }.getOrNull()
            }
            val suBinary = listOf("/system/xbin/su", "/system/bin/su", "/sbin/su").any { File(it).exists() }
            "WiFi service=${wifi != null} enabled=${wifi?.isWifiEnabled} " +
                "p2pFeature=${context.packageManager.hasSystemFeature("android.hardware.wifi.direct")} " +
                "apState=${apState ?: "unknown"} suBinary=$suBinary"
        }.getOrElse { "WiFi probe failed=${it.javaClass.simpleName}" })
        appendLine(runCatching {
            @Suppress("DEPRECATION")
            val bluetooth = BluetoothAdapter.getDefaultAdapter()
            val hybrid = com.shilapi.xcertplay.bluetooth.CarPlayBluetoothManager.get(context)
            val sysfsBt = runCatching {
                File("/sys/class/bluetooth").listFiles()?.map { it.name }?.sorted().orEmpty()
            }.getOrDefault(emptyList())
            "Bluetooth adapter=${bluetooth != null} enabled=${bluetooth?.isEnabled} state=${bluetooth?.state} " +
                "sysfsHci=${if (sysfsBt.isEmpty()) "none" else sysfsBt.joinToString(",")} " +
                "hybridSupported=${hybrid.isSupported()} hybridEnabled=${hybrid.isEnabled()} " +
                "hybridAdapter=${hybrid.getAdapterName()}"
        }.getOrElse { "Bluetooth probe failed=${it.javaClass.simpleName}" })
        appendLine(runCatching {
            val btPackages = vendorBluetoothPackages(context.packageManager)
            "Vendor BT packages=${btPackages.size}" +
                if (btPackages.isEmpty()) "" else " [${btPackages.joinToString(" | ")}]"
        }.getOrElse { "Vendor BT package probe failed=${it.javaClass.simpleName}" })
        appendLine(runCatching {
            val usb = context.applicationContext.getSystemService(Context.USB_SERVICE) as? UsbManager
            val detector = com.shilapi.xcertplay.usbbt.UsbBtDongleDetector(context.applicationContext)
            val dongles = if (usb != null) detector.findDongles(usb) else emptyList()
            val desc = dongles.joinToString(" | ") {
                "vid=0x${it.device.vendorId.toString(16)} pid=0x${it.device.productId.toString(16)} " +
                    "${it.vendorLabel} permission=${usb?.hasPermission(it.device)}"
            }
            val adapterState = runCatching {
                com.shilapi.xcertplay.bluetooth.CarPlayBluetoothManager
                    .get(context.applicationContext).usbDongle?.diagnosticState()
            }.getOrNull()
            "USB-BT dongles=${dongles.size}" +
                (if (desc.isEmpty()) "" else " [$desc]") +
                (if (adapterState != null) " adapter=[$adapterState]" else " adapter=inactive")
        }.getOrElse { "USB-BT dongle probe failed=${it.javaClass.simpleName}" })
    }

    /** Read-only inventory of standalone head-unit Bluetooth packages and exported services (no user data). */
    private fun vendorBluetoothPackages(pm: PackageManager): List<String> {
        val keywords = listOf(
            "bluetooth", "goc", "hsae", "anwsdk", "ivtbts", "blue",
            "tw.bt", "tw.service", "syu.bt", "xyauto", "nwd", "forfan",
        )
        @Suppress("DEPRECATION")
        val packages = runCatching { pm.getInstalledPackages(PackageManager.GET_SERVICES) }.getOrNull()
            ?: return emptyList()
        return packages.asSequence()
            .filter { pkg ->
                val name = pkg.packageName.lowercase()
                !name.startsWith("com.shihab.") && !name.startsWith("com.shilapi.") &&
                    keywords.any { it in name }
            }
            .sortedBy { it.packageName }
            .take(12)
            .map { pkg ->
                val exportedServices = pkg.services.orEmpty()
                    .filter { it.exported }
                    .map { it.name.removePrefix(pkg.packageName) }
                    .take(4)
                if (exportedServices.isEmpty()) pkg.packageName
                else "${pkg.packageName}(svc:${exportedServices.joinToString(",")})"
            }
            .toList()
    }

    fun log(context: Context) {
        report(context).lineSequence().forEach { if (it.isNotBlank()) Log.i("DiPlayLegacyProbe", it) }
    }
}
