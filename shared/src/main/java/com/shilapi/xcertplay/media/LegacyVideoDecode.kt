package com.shilapi.xcertplay.media

import android.os.Build
import com.shilapi.xcertplay.airplay.VideoCodec

/**
 * Decoders to try by name once the default one fails to configure on Android 4.x (API <= 19).
 *
 * `MediaCodec.createDecoderByType` picks whichever decoder the ROM lists first. If that decoder
 * fails configuration on a legacy head unit, try any remaining vendor decoders in listed order
 * before falling back to the software `OMX.google.*` decoder (whose Surface path is weakest on
 * Android 4.2-4.4). Newer platforms keep the direct single software fallback.
 */
internal fun legacyFallbackDecoderOrder(
    vendorNames: List<String>,
    softwareName: String?,
    sdkInt: Int,
): List<String> {
    val software = softwareName?.let(::listOf).orEmpty()
    if (sdkInt !in 1..Build.VERSION_CODES.KITKAT) return software
    return vendorNames.distinct().filterNot { it == softwareName } + software
}

/**
 * Output dequeue wait timeout in microseconds.
 *
 * Android 4.x hardware OMX decoders can look idle when polled with a 0 us timeout while decoding
 * the first IDR frame. Wait briefly before the first rendered frame on API < 21, then return to
 * zero-timeout polling once steady-state rendering has started.
 */
internal fun legacyVideoDrainTimeoutUs(
    hasRenderedFrame: Boolean,
    sdkInt: Int,
    legacyTimeoutUs: Long,
): Long = if (!hasRenderedFrame && sdkInt in 1 until Build.VERSION_CODES.LOLLIPOP) legacyTimeoutUs else 0L

/**
 * Whether to prepend cached Annex B SPS/PPS before [annexB] on API <= 19 / broken legacy decoders.
 *
 * Prepend on the first frame after configure and before every subsequent IDR frame that does not
 * already carry an in-band SPS: KitKat hardware OMX decoders (e.g. Allwinner CedarX) can stop
 * emitting output after a static-screen pause or recovery if random-access points omit SPS/PPS.
 */
internal fun legacyShouldPrependInBandSpsPps(
    annexB: ByteArray,
    codec: VideoCodec,
    firstFrameAfterConfigure: Boolean,
): Boolean {
    if (codec != VideoCodec.H264) return false
    if (MediaCodecSupport.containsAvcSps(annexB)) return false
    return firstFrameAfterConfigure || MediaCodecSupport.isRandomAccess(annexB, codec)
}

/**
 * Whether an output-stall or degenerate-pipeline recovery may rebuild the decoder immediately
 * (while still gated on `!referenceChain.needsKeyFrame` so keyframe waits never thrash).
 *
 * On Android 4.x (API <= 19) vendor OMX decoders can accept 30+ input frames after an idle gap
 * without producing any output until released and recreated.
 */
internal fun legacyRebuildOnVideoStall(sdkInt: Int): Boolean =
    sdkInt in 1..Build.VERSION_CODES.KITKAT
