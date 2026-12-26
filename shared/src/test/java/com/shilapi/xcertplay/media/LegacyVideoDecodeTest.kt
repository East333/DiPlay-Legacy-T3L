package com.shilapi.xcertplay.media

import com.shilapi.xcertplay.airplay.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyVideoDecodeTest {
    @Test
    fun waitsBrieflyBeforeFirstFrameOnlyBelowAndroid5() {
        assertEquals(5_000L, legacyVideoDrainTimeoutUs(hasRenderedFrame = false, sdkInt = 17, legacyTimeoutUs = 5_000L))
        assertEquals(5_000L, legacyVideoDrainTimeoutUs(hasRenderedFrame = false, sdkInt = 19, legacyTimeoutUs = 5_000L))
        assertEquals(0L, legacyVideoDrainTimeoutUs(hasRenderedFrame = true, sdkInt = 19, legacyTimeoutUs = 5_000L))
        assertEquals(0L, legacyVideoDrainTimeoutUs(hasRenderedFrame = false, sdkInt = 21, legacyTimeoutUs = 5_000L))
    }

    @Test
    fun triesRemainingVendorDecodersBeforeSoftwareOnAndroid4x() {
        val order19 = legacyFallbackDecoderOrder(
            vendorNames = listOf("OMX.vendor.avc.alt", "OMX.google.h264.decoder", "OMX.vendor.avc.alt"),
            softwareName = "OMX.google.h264.decoder",
            sdkInt = 19,
        )
        assertEquals(listOf("OMX.vendor.avc.alt", "OMX.google.h264.decoder"), order19)

        val order21 = legacyFallbackDecoderOrder(
            vendorNames = listOf("OMX.vendor.avc.alt", "OMX.google.h264.decoder"),
            softwareName = "OMX.google.h264.decoder",
            sdkInt = 21,
        )
        assertEquals(listOf("OMX.google.h264.decoder"), order21)
    }

    @Test
    fun prependsInBandSpsPpsOnFirstFrameAndSubsequentBareIdrsOnly() {
        val bareIdr = byteArrayOf(0, 0, 0, 1, 0x65, 0x88.toByte())
        val spsAndIdr4 = byteArrayOf(0, 0, 0, 1, 0x67, 0x42, 0, 0, 0, 1, 0x65, 0x88.toByte())
        val spsAndIdr3 = byteArrayOf(0, 0, 1, 0x67, 0x42, 0, 0, 1, 0x65, 0x88.toByte())
        val pFrame = byteArrayOf(0, 0, 0, 1, 0x41, 0x9a.toByte())

        assertTrue(legacyShouldPrependInBandSpsPps(bareIdr, VideoCodec.H264, firstFrameAfterConfigure = true))
        assertTrue(legacyShouldPrependInBandSpsPps(bareIdr, VideoCodec.H264, firstFrameAfterConfigure = false))
        assertTrue(legacyShouldPrependInBandSpsPps(pFrame, VideoCodec.H264, firstFrameAfterConfigure = true))
        assertFalse(legacyShouldPrependInBandSpsPps(pFrame, VideoCodec.H264, firstFrameAfterConfigure = false))
        assertFalse(legacyShouldPrependInBandSpsPps(spsAndIdr4, VideoCodec.H264, firstFrameAfterConfigure = true))
        assertFalse(legacyShouldPrependInBandSpsPps(spsAndIdr3, VideoCodec.H264, firstFrameAfterConfigure = false))
        assertFalse(legacyShouldPrependInBandSpsPps(bareIdr, VideoCodec.H265, firstFrameAfterConfigure = true))
    }

    @Test
    fun rebuildsDecoderOnOutputStallOnlyForAndroid4x() {
        assertFalse(legacyRebuildOnVideoStall(0))
        assertTrue(legacyRebuildOnVideoStall(17))
        assertTrue(legacyRebuildOnVideoStall(19))
        assertFalse(legacyRebuildOnVideoStall(21))
        assertFalse(legacyRebuildOnVideoStall(30))
    }
}
