package com.danielealbano.androidremotecontrolmcp.data.model

/**
 * User-configurable screenshot resolution and JPEG quality settings.
 *
 * @property maxSize Maximum longest-side pixel length (`0` = unscaled native full resolution).
 * @property quality JPEG compression quality (`1..100`).
 * @property isUsingNativeDefault True when the resolution follows the device's auto-detected native resolution.
 */
data class ScreenshotConfig(
    val maxSize: Int = AUTO_NATIVE_MAX_SIZE,
    val quality: Int = DEFAULT_QUALITY,
    val isUsingNativeDefault: Boolean = true,
) {
    /** Upper bound passed to the proportional bitmap resizer, or null when unscaled. */
    val effectiveMaxDimension: Int?
        get() = if (maxSize <= 0) null else maxSize

    companion object {
        /** 0 means native full resolution (no downscaling). */
        const val AUTO_NATIVE_MAX_SIZE = 0

        /** Minimum positive custom longest-side pixel limit. */
        const val MIN_CUSTOM_MAX_SIZE = 100

        /** Maximum positive custom longest-side pixel limit. */
        const val MAX_CUSTOM_MAX_SIZE = 8192

        /** Default JPEG compression quality. */
        const val DEFAULT_QUALITY = 90

        /** Minimum valid JPEG quality. */
        const val MIN_QUALITY = 1

        /** Maximum valid JPEG quality. */
        const val MAX_QUALITY = 100
    }
}
