package com.danielealbano.androidremotecontrolmcp.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.danielealbano.androidremotecontrolmcp.R
import com.danielealbano.androidremotecontrolmcp.data.model.ScreenshotConfig
import com.danielealbano.androidremotecontrolmcp.data.repository.ScreenshotSettings
import com.danielealbano.androidremotecontrolmcp.di.IoDispatcher
import com.danielealbano.androidremotecontrolmcp.services.screencapture.NativeDisplayResolution
import com.danielealbano.androidremotecontrolmcp.utils.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScreenshotSettingsViewModel
    @Inject
    constructor(
        private val screenshotSettings: ScreenshotSettings,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val _nativeResolution = MutableStateFlow(screenshotSettings.getNativeDisplayResolution())
        val nativeResolution: StateFlow<NativeDisplayResolution> = _nativeResolution.asStateFlow()

        private val initialMaxSize = _nativeResolution.value.longestSide
        private val _screenshotConfig =
            MutableStateFlow(
                ScreenshotConfig(
                    maxSize = initialMaxSize,
                    quality = ScreenshotConfig.DEFAULT_QUALITY,
                    isUsingNativeDefault = true,
                ),
            )
        val screenshotConfig: StateFlow<ScreenshotConfig> = _screenshotConfig.asStateFlow()

        private val _maxSizeInput = MutableStateFlow(initialMaxSize.toString())
        val maxSizeInput: StateFlow<String> = _maxSizeInput.asStateFlow()

        private val _maxSizeError = MutableStateFlow<UiText?>(null)
        val maxSizeError: StateFlow<UiText?> = _maxSizeError.asStateFlow()

        private val _qualityInput = MutableStateFlow(ScreenshotConfig.DEFAULT_QUALITY.toString())
        val qualityInput: StateFlow<String> = _qualityInput.asStateFlow()

        private val _qualityError = MutableStateFlow<UiText?>(null)
        val qualityError: StateFlow<UiText?> = _qualityError.asStateFlow()

        init {
            viewModelScope.launch(ioDispatcher) {
                screenshotSettings.screenshotConfig.collect { config ->
                    _screenshotConfig.value = config
                    _maxSizeInput.value = config.maxSize.toString()
                    _maxSizeError.value = null
                    _qualityInput.value = config.quality.toString()
                    _qualityError.value = null
                }
            }
        }

        fun refreshNativeResolution() {
            _nativeResolution.value = screenshotSettings.getNativeDisplayResolution()
        }

        @Suppress("ReturnCount")
        fun updateMaxSizeInput(input: String) {
            _maxSizeInput.value = input
            if (input.isBlank()) {
                _maxSizeError.value = UiText(R.string.screenshot_max_size_error_required)
                return
            }
            val parsed = input.trim().toIntOrNull()
            if (parsed == null) {
                _maxSizeError.value = UiText(R.string.screenshot_error_not_a_number)
                return
            }
            if (screenshotSettings.validateScreenshotMaxSize(parsed).isFailure) {
                _maxSizeError.value =
                    UiText(
                        R.string.screenshot_max_size_error_range,
                        listOf(ScreenshotConfig.MIN_CUSTOM_MAX_SIZE, ScreenshotConfig.MAX_CUSTOM_MAX_SIZE),
                    )
                return
            }
            _maxSizeError.value = null
            viewModelScope.launch(ioDispatcher) {
                screenshotSettings.updateScreenshotMaxSize(parsed)
            }
        }

        fun selectPresetMaxSize(maxSize: Int) {
            _maxSizeInput.value = maxSize.toString()
            _maxSizeError.value = null
            viewModelScope.launch(ioDispatcher) {
                screenshotSettings.updateScreenshotMaxSize(maxSize)
            }
        }

        fun resetMaxSizeToNative() {
            _maxSizeError.value = null
            viewModelScope.launch(ioDispatcher) {
                screenshotSettings.resetScreenshotMaxSizeToNative()
            }
        }

        fun updateQuality(quality: Int) {
            if (screenshotSettings.validateScreenshotQuality(quality).isFailure) return
            _qualityInput.value = quality.toString()
            _qualityError.value = null
            viewModelScope.launch(ioDispatcher) {
                screenshotSettings.updateScreenshotQuality(quality)
            }
        }

        @Suppress("ReturnCount")
        fun updateQualityInput(input: String) {
            _qualityInput.value = input
            if (input.isBlank()) {
                _qualityError.value = UiText(R.string.screenshot_quality_error_required)
                return
            }
            val parsed = input.trim().toIntOrNull()
            if (parsed == null) {
                _qualityError.value = UiText(R.string.screenshot_error_not_a_number)
                return
            }
            if (screenshotSettings.validateScreenshotQuality(parsed).isFailure) {
                _qualityError.value =
                    UiText(
                        R.string.screenshot_quality_error_range,
                        listOf(ScreenshotConfig.MIN_QUALITY, ScreenshotConfig.MAX_QUALITY),
                    )
                return
            }
            _qualityError.value = null
            viewModelScope.launch(ioDispatcher) {
                screenshotSettings.updateScreenshotQuality(parsed)
            }
        }

        fun resetAllToDefaults() {
            _maxSizeError.value = null
            _qualityError.value = null
            viewModelScope.launch(ioDispatcher) {
                screenshotSettings.resetScreenshotMaxSizeToNative()
                screenshotSettings.updateScreenshotQuality(ScreenshotConfig.DEFAULT_QUALITY)
            }
        }
    }
