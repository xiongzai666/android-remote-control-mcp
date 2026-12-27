@file:Suppress("FunctionNaming", "LongMethod")

package com.danielealbano.androidremotecontrolmcp.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.danielealbano.androidremotecontrolmcp.R
import com.danielealbano.androidremotecontrolmcp.data.model.ScreenshotConfig
import com.danielealbano.androidremotecontrolmcp.services.screencapture.NativeDisplayResolution
import com.danielealbano.androidremotecontrolmcp.ui.components.TopBarBackButton
import com.danielealbano.androidremotecontrolmcp.ui.components.TopBarTitle
import com.danielealbano.androidremotecontrolmcp.ui.viewmodels.ScreenshotSettingsViewModel
import kotlin.math.roundToInt

private val RESOLUTION_PRESETS = listOf(1600, 1280, 700)
private val QUALITY_PRESETS = listOf(75, 85, 90, 95, 100)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScreenshotSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScreenshotSettingsViewModel = hiltViewModel(),
) {
    val nativeResolution by viewModel.nativeResolution.collectAsStateWithLifecycle()
    val config by viewModel.screenshotConfig.collectAsStateWithLifecycle()
    val maxSizeInput by viewModel.maxSizeInput.collectAsStateWithLifecycle()
    val maxSizeError by viewModel.maxSizeError.collectAsStateWithLifecycle()
    val qualityInput by viewModel.qualityInput.collectAsStateWithLifecycle()
    val qualityError by viewModel.qualityError.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshNativeResolution()
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { TopBarTitle(stringResource(R.string.settings_screenshot_title)) },
            navigationIcon = { TopBarBackButton(onClick = onBack) },
            windowInsets = WindowInsets(0),
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
        ) {
            NativeResolutionCard(nativeResolution = nativeResolution)

            Spacer(modifier = Modifier.height(20.dp))

            ResolutionSection(
                nativeResolution = nativeResolution,
                config = config,
                maxSizeInput = maxSizeInput,
                maxSizeError = maxSizeError?.resolve(),
                onInputChanged = viewModel::updateMaxSizeInput,
                onSelectPreset = viewModel::selectPresetMaxSize,
                onSelectNative = viewModel::resetMaxSizeToNative,
            )

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(20.dp))

            QualitySection(
                quality = config.quality,
                qualityInput = qualityInput,
                qualityError = qualityError?.resolve(),
                onSliderChanged = viewModel::updateQuality,
                onInputChanged = viewModel::updateQualityInput,
            )

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedButton(
                onClick = viewModel::resetAllToDefaults,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.screenshot_reset_defaults))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.screenshot_live_apply_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NativeResolutionCard(nativeResolution: NativeDisplayResolution) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.screenshot_native_detected_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text =
                    if (nativeResolution.isValid) {
                        stringResource(
                            R.string.screenshot_native_detected_value,
                            nativeResolution.width,
                            nativeResolution.height,
                        )
                    } else {
                        stringResource(R.string.screenshot_native_detected_unavailable)
                    },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.screenshot_native_detected_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResolutionSection(
    nativeResolution: NativeDisplayResolution,
    config: ScreenshotConfig,
    maxSizeInput: String,
    maxSizeError: String?,
    onInputChanged: (String) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onSelectNative: () -> Unit,
) {
    Text(
        text = stringResource(R.string.screenshot_resolution_section_title),
        style = MaterialTheme.typography.titleMedium,
    )
    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = maxSizeInput,
        onValueChange = onInputChanged,
        label = { Text(stringResource(R.string.screenshot_max_size_label)) },
        isError = maxSizeError != null,
        supportingText = {
            if (maxSizeError != null) {
                Text(maxSizeError)
            } else {
                Text(stringResource(R.string.screenshot_max_size_helper))
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    if (nativeResolution.isValid) {
        val (outW, outH) = nativeResolution.effectiveOutputSize(config.maxSize)
        val previewText =
            if (config.isUsingNativeDefault) {
                stringResource(R.string.screenshot_effective_output_native, outW, outH)
            } else {
                stringResource(R.string.screenshot_effective_output_scaled, outW, outH)
            }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = previewText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val nativeLabel =
            if (nativeResolution.isValid) {
                stringResource(R.string.screenshot_preset_native_with_px, nativeResolution.longestSide)
            } else {
                stringResource(R.string.screenshot_preset_native)
            }
        FilterChip(
            selected = config.isUsingNativeDefault,
            onClick = onSelectNative,
            label = { Text(nativeLabel) },
        )

        val visiblePresets =
            if (nativeResolution.isValid) {
                RESOLUTION_PRESETS.filter { it < nativeResolution.longestSide }
            } else {
                RESOLUTION_PRESETS
            }
        visiblePresets.forEach { preset ->
            FilterChip(
                selected = !config.isUsingNativeDefault && config.maxSize == preset,
                onClick = { onSelectPreset(preset) },
                label = { Text(stringResource(R.string.screenshot_preset_px, preset)) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QualitySection(
    quality: Int,
    qualityInput: String,
    qualityError: String?,
    onSliderChanged: (Int) -> Unit,
    onInputChanged: (String) -> Unit,
) {
    var pendingQuality by remember(quality) { mutableStateOf<Int?>(null) }
    val visibleQuality = pendingQuality ?: quality

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.screenshot_quality_section_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$visibleQuality / 100",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }

    Slider(
        value = visibleQuality.toFloat(),
        onValueChange = { pendingQuality = it.roundToInt().coerceIn(ScreenshotConfig.MIN_QUALITY, ScreenshotConfig.MAX_QUALITY) },
        onValueChangeFinished = {
            val selected = pendingQuality
            pendingQuality = null
            if (selected != null && selected != quality) {
                onSliderChanged(selected)
            }
        },
        valueRange = ScreenshotConfig.MIN_QUALITY.toFloat()..ScreenshotConfig.MAX_QUALITY.toFloat(),
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(6.dp))

    OutlinedTextField(
        value = qualityInput,
        onValueChange = onInputChanged,
        label = { Text(stringResource(R.string.screenshot_quality_label)) },
        isError = qualityError != null,
        supportingText = {
            if (qualityError != null) {
                Text(qualityError)
            } else {
                Text(stringResource(R.string.screenshot_quality_helper))
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        QUALITY_PRESETS.forEach { preset ->
            val label =
                if (preset == ScreenshotConfig.DEFAULT_QUALITY) {
                    stringResource(R.string.screenshot_quality_preset_default, preset)
                } else {
                    preset.toString()
                }
            FilterChip(
                selected = quality == preset,
                onClick = { onSliderChanged(preset) },
                label = { Text(label) },
            )
        }
    }
}
