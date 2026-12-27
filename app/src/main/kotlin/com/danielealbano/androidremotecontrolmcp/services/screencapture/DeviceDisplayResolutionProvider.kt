package com.danielealbano.androidremotecontrolmcp.services.screencapture

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Physical native display resolution detected from the Android device.
 *
 * @property width Display width in physical pixels.
 * @property height Display height in physical pixels.
 */
data class NativeDisplayResolution(
    val width: Int,
    val height: Int,
) {
    /** Longest side in pixels, or `0` when the resolution could not be determined. */
    val longestSide: Int
        get() = maxOf(width, height).coerceAtLeast(0)

    /** True when both dimensions are strictly positive. */
    val isValid: Boolean
        get() = width > 0 && height > 0

    /**
     * Computes the effective screenshot width/height that [ScreenshotEncoder.resizeBitmapProportional]
     * produces for [maxSize] (`0` means unscaled native full resolution).
     */
    fun effectiveOutputSize(maxSize: Int): Pair<Int, Int> {
        if (!isValid) return 0 to 0
        if (maxSize <= 0 || maxSize >= longestSide) return width to height
        val scale = maxSize.toFloat() / longestSide.toFloat()
        val outWidth = (width * scale).toInt().coerceAtLeast(1)
        val outHeight = (height * scale).toInt().coerceAtLeast(1)
        return outWidth to outHeight
    }
}

/** Provides the device's physical native screen resolution. */
interface DeviceDisplayResolutionProvider {
    fun getNativeDisplayResolution(): NativeDisplayResolution
}

/**
 * Reads the device's physical native screen resolution via [DisplayManager], falling back to
 * [android.util.DisplayMetrics] if needed. Safe to call from an application context at any time
 * without requiring an active Activity or AccessibilityService.
 */
class AndroidDeviceDisplayResolutionProvider
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : DeviceDisplayResolutionProvider {
        @Suppress("TooGenericExceptionCaught")
        override fun getNativeDisplayResolution(): NativeDisplayResolution {
            try {
                val displayManager = context.getSystemService(DisplayManager::class.java)
                val mode = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.mode
                if (mode != null && mode.physicalWidth > 0 && mode.physicalHeight > 0) {
                    return NativeDisplayResolution(
                        width = mode.physicalWidth,
                        height = mode.physicalHeight,
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to read physical display mode; falling back to displayMetrics", e)
            }

            val metrics = context.resources.displayMetrics
            return if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
                NativeDisplayResolution(width = metrics.widthPixels, height = metrics.heightPixels)
            } else {
                NativeDisplayResolution(width = 0, height = 0)
            }
        }

        companion object {
            private const val TAG = "MCP:DisplayResolution"
        }
    }
