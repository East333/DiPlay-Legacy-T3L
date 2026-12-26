package com.shilapi.xcertplay.compat

import android.os.Build
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllwinnerLegacyCompatTest {
    @Test
    fun matchesAllwinnerAndT3HeadUnitsOnKitKat() {
        assertTrue(
            isAllwinnerKitKatHeadUnit(
                sdkInt = Build.VERSION_CODES.KITKAT,
                hardware = "sun8i",
                board = "exdroid",
                brand = "Allwinner",
                manufacturer = "Allwinner",
            ),
        )
        assertTrue(
            isAllwinnerKitKatHeadUnit(
                sdkInt = Build.VERSION_CODES.JELLY_BEAN_MR1,
                hardware = "unknown",
                board = "t3l_p1",
                brand = "generic",
                manufacturer = "generic",
            ),
        )
        assertTrue(
            isAllwinnerKitKatHeadUnit(
                sdkInt = Build.VERSION_CODES.KITKAT,
                hardware = "unknown",
                board = "unknown",
                brand = "unknown",
                manufacturer = "unknown",
                device = "quad_t3",
                product = "quad_t3",
            ),
        )
    }

    @Test
    fun ignoresModernAndroidAndNonAllwinnerHardware() {
        assertFalse(
            isAllwinnerKitKatHeadUnit(
                sdkInt = Build.VERSION_CODES.LOLLIPOP,
                hardware = "sun8i",
                board = "exdroid",
                brand = "Allwinner",
                manufacturer = "Allwinner",
            ),
        )
        assertFalse(
            isAllwinnerKitKatHeadUnit(
                sdkInt = 0,
                hardware = "sun8i",
                board = "exdroid",
                brand = "Allwinner",
                manufacturer = "Allwinner",
            ),
        )
        assertFalse(
            isAllwinnerKitKatHeadUnit(
                sdkInt = Build.VERSION_CODES.KITKAT,
                hardware = "mt8227l",
                board = "ac8227l",
                brand = "generic",
                manufacturer = "MediaTek",
                device = "gt30",
                product = "mt3360",
            ),
        )
    }
}
