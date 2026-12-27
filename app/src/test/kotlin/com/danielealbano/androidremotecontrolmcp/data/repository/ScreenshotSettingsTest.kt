package com.danielealbano.androidremotecontrolmcp.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.danielealbano.androidremotecontrolmcp.data.model.ScreenshotConfig
import com.danielealbano.androidremotecontrolmcp.services.screencapture.DeviceDisplayResolutionProvider
import com.danielealbano.androidremotecontrolmcp.services.screencapture.NativeDisplayResolution
import com.danielealbano.androidremotecontrolmcp.testutil.RecordingServerLogRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("ScreenshotSettings")
class ScreenshotSettingsTest {
    @TempDir
    lateinit var tempDir: File

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private var fileCounter = 0

    private fun createSettings(nativeRes: NativeDisplayResolution): ScreenshotSettingsImpl {
        fileCounter++
        val dataStore: DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                scope = testScope.backgroundScope,
                produceFile = { File(tempDir, "screenshot_settings_$fileCounter.preferences_pb") },
            )
        val logger =
            SettingsChangeLogger(
                RecordingServerLogRepository(),
                testDispatcher,
                SettingsChangeLogger.COALESCE_WINDOW_MS,
            )
        val provider =
            object : DeviceDisplayResolutionProvider {
                override fun getNativeDisplayResolution(): NativeDisplayResolution = nativeRes
            }
        return ScreenshotSettingsImpl(dataStore, provider, logger)
    }

    @Test
    fun `fresh install automatically uses detected native full resolution and quality 90`() =
        testScope.runTest {
            val settings1080p = createSettings(NativeDisplayResolution(1080, 2400))
            val config1080p = settings1080p.getScreenshotConfig()
            assertEquals(2400, config1080p.maxSize)
            assertEquals(90, config1080p.quality)
            assertTrue(config1080p.isUsingNativeDefault)

            val settings2k = createSettings(NativeDisplayResolution(1440, 3200))
            val config2k = settings2k.getScreenshotConfig()
            assertEquals(3200, config2k.maxSize)
            assertEquals(90, config2k.quality)
            assertTrue(config2k.isUsingNativeDefault)
        }

    @Test
    fun `customizing maxSize and quality persists and resetting restores native resolution`() =
        testScope.runTest {
            val settings = createSettings(NativeDisplayResolution(1080, 2400))

            settings.updateScreenshotMaxSize(1280)
            settings.updateScreenshotQuality(75)
            val custom = settings.getScreenshotConfig()
            assertEquals(1280, custom.maxSize)
            assertEquals(75, custom.quality)
            assertFalse(custom.isUsingNativeDefault)

            settings.resetScreenshotMaxSizeToNative()
            val restored = settings.getScreenshotConfig()
            assertEquals(2400, restored.maxSize)
            assertEquals(75, restored.quality)
            assertTrue(restored.isUsingNativeDefault)
        }

    @Test
    fun `native display resolution computes exact proportional output preview`() {
        val res = NativeDisplayResolution(1080, 2400)
        assertEquals(1080 to 2400, res.effectiveOutputSize(0))
        assertEquals(1080 to 2400, res.effectiveOutputSize(2400))
        assertEquals(576 to 1280, res.effectiveOutputSize(1280))
        assertEquals(315 to 700, res.effectiveOutputSize(700))
    }

    @Test
    fun `validation enforces allowed resolution and quality bounds`() {
        val settings = createSettings(NativeDisplayResolution(1080, 2400))
        assertTrue(settings.validateScreenshotMaxSize(0).isSuccess)
        assertTrue(settings.validateScreenshotMaxSize(ScreenshotConfig.MIN_CUSTOM_MAX_SIZE).isSuccess)
        assertTrue(settings.validateScreenshotMaxSize(ScreenshotConfig.MAX_CUSTOM_MAX_SIZE).isSuccess)
        assertTrue(settings.validateScreenshotMaxSize(-1).isFailure)
        assertTrue(settings.validateScreenshotMaxSize(99).isFailure)
        assertTrue(settings.validateScreenshotMaxSize(9000).isFailure)

        assertTrue(settings.validateScreenshotQuality(1).isSuccess)
        assertTrue(settings.validateScreenshotQuality(90).isSuccess)
        assertTrue(settings.validateScreenshotQuality(100).isSuccess)
        assertTrue(settings.validateScreenshotQuality(0).isFailure)
        assertTrue(settings.validateScreenshotQuality(101).isFailure)
    }
}
