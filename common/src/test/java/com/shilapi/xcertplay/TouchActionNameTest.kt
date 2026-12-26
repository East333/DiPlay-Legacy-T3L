package com.shilapi.xcertplay

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class TouchActionNameTest {
    @Test
    fun formatsCommonTouchActionsWithoutApi19Method() {
        assertEquals("ACTION_DOWN", touchActionName(MotionEvent.ACTION_DOWN))
        assertEquals("ACTION_UP", touchActionName(MotionEvent.ACTION_UP))
        assertEquals("ACTION_MOVE", touchActionName(MotionEvent.ACTION_MOVE))
        assertEquals("ACTION_CANCEL", touchActionName(MotionEvent.ACTION_CANCEL))
        assertEquals("ACTION_POINTER_DOWN", touchActionName(MotionEvent.ACTION_POINTER_DOWN))
        assertEquals("ACTION_POINTER_UP", touchActionName(MotionEvent.ACTION_POINTER_UP))
        assertEquals("99", touchActionName(99))
    }
}
