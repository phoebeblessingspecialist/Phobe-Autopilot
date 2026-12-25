package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CheckFrequency
import com.example.core.CheckType
import com.example.core.UrlError
import com.example.core.UrlValidationResult
import com.example.core.VerificationMethod
import com.example.core.ViewportMode
import com.example.ui.MonitorFormState
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonitorSetupScreen(
    formState: MonitorFormState,
    onNameChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onCheckTypeChange: (CheckType) -> Unit,
    onViewportChange: (ViewportMode) -> Unit,
    onDurationChange: (Int) -> Unit,
    onFrequencyChange: (CheckFrequency) -> Unit,
    onNotifyFailureChange: (Boolean) -> Unit,
    onNotifyChangeChange: (Boolean) -> Unit,
    onNotifyWeeklyChange: (Boolean) -> Unit,
    onVerificationMethodChange: (VerificationMethod) -> Unit,
    onRegenerateToken: () -> Unit,
    onVerifyOwnership: () -> Unit,
    onSaveAndStart: () -> Unit,
    onCopiedToast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val validUrl = formState.urlValidation as? UrlValidationResult.Valid
    val urlErrorText = if (formState.urlInput.isNotBlank() && formState.urlValidation is UrlValidationResult.Invalid) {
        when (formState.urlValidation.reason) {
            UrlError.EMPTY -> stringResource(R.string.monitor_url_error_empty)
            UrlError.INVALID_SCHEME -> stringResource(R.string.monitor_url_error_scheme)
            UrlError.INVALID_HOST -> stringResource(R.string.monitor_url_error_invalid)
            UrlError.PRIVATE_HOST -> stringResource(R.string.monitor_url_error_private)
        }
    } else {
        null
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.monitor_readonly_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            // Check Type Segmented Control
            FormSectionCard(title = stringResource(R.string.monitor_field_check_type)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    SingleChoiceSegmentedButtonRow {
                        CheckType.entries.forEachIndexed { index, type ->
                            SegmentedButton(
                                selected = formState.checkType == type,
                                onClick = { onCheckTypeChange(type) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = CheckType.entries.size),
                                modifier = Modifier.testTag("monitor_type_${type.name.lowercase()}"),
                                label = {
                                    Text(
                                        text = when (type) {
                                            CheckType.WEBSITE_CHECK -> stringResource(R.string.monitor_type_website_check)
                                            CheckType.SITE_CRAWL -> stringResource(R.string.monitor_type_site_crawl)
                                            CheckType.CONTENT_CHANGE -> stringResource(R.string.monitor_type_content_change)
                                            CheckType.SCREENSHOT -> stringResource(R.string.monitor_type_screenshot)
                                        },
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Target URL & Name
            FormSectionCard(title = stringResource(R.string.monitor_field_url)) {
                OutlinedTextField(
                    value = formState.urlInput,
                    onValueChange = onUrlChange,
                    label = { Text(stringResource(R.string.monitor_field_url)) },
                    placeholder = { Text(stringResource(R.string.monitor_field_url_hint)) },
                    isError = urlErrorText != null,
                    supportingText = urlErrorText?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monitor_url_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = formState.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.monitor_field_name)) },
                    placeholder = { Text(stringResource(R.string.monitor_field_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monitor_name_input"),
                )
            }

            // Viewport & Frequency & Duration
            FormSectionCard(title = stringResource(R.string.monitor_field_viewport)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ViewportMode.entries.forEach { vp ->
                        FilterChip(
                            selected = formState.viewport == vp,
                            onClick = { onViewportChange(vp) },
                            modifier = Modifier.testTag("monitor_viewport_${vp.name.lowercase()}"),
                            label = { Text(vp.label) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.monitor_field_duration),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.monitor_duration_value, formState.maxRunMinutes),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = formState.maxRunMinutes.toFloat(),
                    onValueChange = { onDurationChange(it.toInt()) },
                    valueRange = 1f..10f,
                    steps = 8,
                    modifier = Modifier.testTag("monitor_duration_slider"),
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.monitor_field_frequency),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CheckFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = formState.frequency == freq,
                            onClick = { onFrequencyChange(freq) },
                            modifier = Modifier.testTag("monitor_freq_${freq.name.lowercase()}"),
                            label = { Text(freq.label) },
                        )
                    }
                }
            }

            // Notifications switches
            FormSectionCard(title = stringResource(R.string.monitor_field_notifications)) {
                ToggleRow(
                    label = stringResource(R.string.monitor_notify_failure),
                    checked = formState.notifyOnFailure,
                    onCheckedChange = onNotifyFailureChange,
                    testTag = "monitor_notify_failure_switch",
                )
                ToggleRow(
                    label = stringResource(R.string.monitor_notify_content_change),
                    checked = formState.notifyOnContentChange,
                    onCheckedChange = onNotifyChangeChange,
                    testTag = "monitor_notify_change_switch",
                )
                ToggleRow(
                    label = stringResource(R.string.monitor_notify_weekly_report),
                    checked = formState.notifyWeeklyReport,
                    onCheckedChange = onNotifyWeeklyChange,
                    testTag = "monitor_notify_weekly_switch",
                )
            }

            Button(
                onClick = onSaveAndStart,
                enabled = validUrl != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("monitor_save_start_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.monitor_save_start),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
