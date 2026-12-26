package com.shilapi.xcertplay.compat

import android.os.Build
import java.util.Locale

private val T3_TOKEN = Regex("""(^|[^a-z0-9])t3l?([^a-z0-9]|$)""")

/**
 * True when running on an Allwinner head unit (e.g. T3 / T3L, sun8i / exdroid) running
 * Android 4.x (real API <= 19, including ROMs that spoof a higher [Build.VERSION.SDK_INT]).
 *
 * Used to automatically enable conservative single-pass wired USB startup, avoid live NCM
 * interface resets/reclaims underneath concurrent bulk reads, and pace wired discovery and
 * CarPlay StartSession so the kernel USB hub is not wedged.
 */
fun isAllwinnerKitKatHeadUnit(): Boolean = isAllwinnerKitKatHeadUnit(
    sdkInt = realSdkInt(),
    hardware = Build.HARDWARE,
    board = Build.BOARD,
    brand = Build.BRAND,
    manufacturer = Build.MANUFACTURER,
    device = Build.DEVICE,
    product = Build.PRODUCT,
)

internal fun isAllwinnerKitKatHeadUnit(
    sdkInt: Int,
    hardware: String?,
    board: String?,
    brand: String?,
    manufacturer: String?,
    device: String? = null,
    product: String? = null,
): Boolean {
    if (sdkInt !in 1..Build.VERSION_CODES.KITKAT) return false
    val fields = listOfNotNull(hardware, board, brand, manufacturer, device, product)
        .map { it.lowercase(Locale.US) }
    return fields.any { token ->
        token.contains("sun8i") ||
            token.contains("allwinner") ||
            token.contains("exdroid") ||
            T3_TOKEN.containsMatchIn(token)
    }
}
