package com.danielealbano.androidremotecontrolmcp.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.danielealbano.androidremotecontrolmcp.R
import com.danielealbano.androidremotecontrolmcp.data.model.ScreenshotConfig
import com.danielealbano.androidremotecontrolmcp.services.screencapture.DeviceDisplayResolutionProvider
import com.danielealbano.androidremotecontrolmcp.services.screencapture.NativeDisplayResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject

private val SCREENSHOT_MAX_SIZE_KEY = intPreferencesKey("screenshot_max_size")
private val SCREENSHOT_QUALITY_KEY = intPreferencesKey("screenshot_quality")

/**
 * Persisted screenshot resolution and JPEG quality settings.
 *
 * When no custom resolution has been saved yet (fresh install), defaults automatically to the
 * device's physical native full resolution reported by [DeviceDisplayResolutionProvider] and
 * JPEG quality [ScreenshotConfig.DEFAULT_QUALITY] (90).
 */
interface ScreenshotSettings {
    val screenshotConfig: Flow<ScreenshotConfig>

    fun getNativeDisplayResolution(): NativeDisplayResolution

    suspend fun getScreenshotConfig(): ScreenshotConfig

    suspend fun updateScreenshotMaxSize(maxSize: Int)

    suspend fun resetScreenshotMaxSizeToNative()

    suspend fun updateScreenshotQuality(quality: Int)

    fun validateScreenshotMaxSize(maxSize: Int): Result<Int>

    fun validateScreenshotQuality(quality: Int): Result<Int>

    companion object {
        /** Fixed in-memory implementation for unit tests and defaults. */
        fun fixed(
            config: ScreenshotConfig = ScreenshotConfig(),
            nativeResolution: NativeDisplayResolution = NativeDisplayResolution(0, 0),
        ): ScreenshotSettings =
            object : ScreenshotSettings {
                private val state = MutableStateFlow(config)
                override val screenshotConfig: Flow<ScreenshotConfig> = state

                override fun getNativeDisplayResolution(): NativeDisplayResolution = nativeResolution

                override suspend fun getScreenshotConfig(): ScreenshotConfig = state.value

                override suspend fun updateScreenshotMaxSize(maxSize: Int) {
                    val valid = validateScreenshotMaxSize(maxSize).getOrThrow()
                    val isNative = valid == 0 || (nativeResolution.isValid && valid == nativeResolution.longestSide)
                    state.value = state.value.copy(maxSize = valid, isUsingNativeDefault = isNative)
                }

                override suspend fun resetScreenshotMaxSizeToNative() {
                    state.value =
                        state.value.copy(
                            maxSize = nativeResolution.longestSide,
                            isUsingNativeDefault = true,
                        )
                }

                override suspend fun updateScreenshotQuality(quality: Int) {
                    val valid = validateScreenshotQuality(quality).getOrThrow()
                    state.value = state.value.copy(quality = valid)
                }

                override fun validateScreenshotMaxSize(maxSize: Int): Result<Int> =
                    validateScreenshotMaxSizeValue(maxSize)

                override fun validateScreenshotQuality(quality: Int): Result<Int> =
                    validateScreenshotQualityValue(quality)
            }
    }
}

internal fun validateScreenshotMaxSizeValue(maxSize: Int): Result<Int> =
    if (
        maxSize == ScreenshotConfig.AUTO_NATIVE_MAX_SIZE ||
        maxSize in ScreenshotConfig.MIN_CUSTOM_MAX_SIZE..ScreenshotConfig.MAX_CUSTOM_MAX_SIZE
    ) {
        Result.success(maxSize)
    } else {
        Result.failure(
            IllegalArgumentException(
                "Screenshot max size must be 0 (native) or between " +
                    "${ScreenshotConfig.MIN_CUSTOM_MAX_SIZE} and ${ScreenshotConfig.MAX_CUSTOM_MAX_SIZE} px",
            ),
        )
    }

internal fun validateScreenshotQualityValue(quality: Int): Result<Int> =
    if (quality in ScreenshotConfig.MIN_QUALITY..ScreenshotConfig.MAX_QUALITY) {
        Result.success(quality)
    } else {
        Result.failure(
            IllegalArgumentException(
                "Screenshot quality must be between " +
                    "${ScreenshotConfig.MIN_QUALITY} and ${ScreenshotConfig.MAX_QUALITY}",
            ),
        )
    }

class ScreenshotSettingsImpl
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
        private val displayResolutionProvider: DeviceDisplayResolutionProvider,
        private val settingsChangeLogger: SettingsChangeLogger,
    ) : ScreenshotSettings {
        override val screenshotConfig: Flow<ScreenshotConfig> =
            dataStore.data.map { prefs -> mapPreferencesToScreenshotConfig(prefs) }

        override fun getNativeDisplayResolution(): NativeDisplayResolution =
            displayResolutionProvider.getNativeDisplayResolution()

        override suspend fun getScreenshotConfig(): ScreenshotConfig =
            mapPreferencesToScreenshotConfig(dataStore.data.first())

        override suspend fun updateScreenshotMaxSize(maxSize: Int) {
            val valid = validateScreenshotMaxSize(maxSize).getOrThrow()
            val nativeRes = displayResolutionProvider.getNativeDisplayResolution()
            dataStore.edit { prefs ->
                val old = mapPreferencesToScreenshotConfig(prefs).maxSize
                if (valid == ScreenshotConfig.AUTO_NATIVE_MAX_SIZE || (nativeRes.isValid && valid == nativeRes.longestSide)) {
                    // Store 0 when explicitly set to native/auto so future resolution changes stay native,
                    // or store explicit value if custom. Removing the key reverts to auto-detected native.
                    prefs.remove(SCREENSHOT_MAX_SIZE_KEY)
                } else {
                    prefs[SCREENSHOT_MAX_SIZE_KEY] = valid
                }
                val newDisplay = if (valid == 0 && nativeRes.isValid) nativeRes.longestSide else valid
                settingsChangeLogger.submit(
                    SCREENSHOT_MAX_SIZE_KEY.name,
                    old.toString(),
                    newDisplay.toString(),
                    changed(R.string.log_screenshot_max_size_changed),
                )
            }
        }

        override suspend fun resetScreenshotMaxSizeToNative() {
            val nativeRes = displayResolutionProvider.getNativeDisplayResolution()
            dataStore.edit { prefs ->
                val old = mapPreferencesToScreenshotConfig(prefs).maxSize
                prefs.remove(SCREENSHOT_MAX_SIZE_KEY)
                val target = nativeRes.longestSide
                settingsChangeLogger.submit(
                    SCREENSHOT_MAX_SIZE_KEY.name,
                    old.toString(),
                    target.toString(),
                    changed(R.string.log_screenshot_max_size_changed),
                )
            }
        }

        override suspend fun updateScreenshotQuality(quality: Int) {
            val valid = validateScreenshotQuality(quality).getOrThrow()
            dataStore.edit { prefs ->
                val old = prefs[SCREENSHOT_QUALITY_KEY] ?: ScreenshotConfig.DEFAULT_QUALITY
                prefs[SCREENSHOT_QUALITY_KEY] = valid
                settingsChangeLogger.submit(
                    SCREENSHOT_QUALITY_KEY.name,
                    old.toString(),
                    valid.toString(),
                    changed(R.string.log_screenshot_quality_changed),
                )
            }
        }

        override fun validateScreenshotMaxSize(maxSize: Int): Result<Int> =
            validateScreenshotMaxSizeValue(maxSize)

        override fun validateScreenshotQuality(quality: Int): Result<Int> =
            validateScreenshotQualityValue(quality)

        private fun mapPreferencesToScreenshotConfig(prefs: Preferences): ScreenshotConfig {
            val nativeRes = displayResolutionProvider.getNativeDisplayResolution()
            val storedMaxSize = prefs[SCREENSHOT_MAX_SIZE_KEY]
            val maxSize = storedMaxSize ?: nativeRes.longestSide
            val isNativeDefault =
                storedMaxSize == null ||
                    storedMaxSize == ScreenshotConfig.AUTO_NATIVE_MAX_SIZE ||
                    (nativeRes.isValid && storedMaxSize == nativeRes.longestSide)
            val quality =
                (prefs[SCREENSHOT_QUALITY_KEY] ?: ScreenshotConfig.DEFAULT_QUALITY)
                    .coerceIn(ScreenshotConfig.MIN_QUALITY, ScreenshotConfig.MAX_QUALITY)
            return ScreenshotConfig(
                maxSize = maxSize,
                quality = quality,
                isUsingNativeDefault = isNativeDefault,
            )
        }
    }
