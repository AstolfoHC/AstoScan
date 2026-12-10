/*
 * Copyright 2025-2026 The FairScan authors
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 *
 * Modified by the AstoScan authors for the AstoScan fork.
 */
package app.astoscan.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.astoscan.R
import app.astoscan.domain.ExportQuality
import app.astoscan.domain.export.ExportFormat
import app.astoscan.domain.export.PaperSize
import app.astoscan.ui.components.AppTab
import app.astoscan.ui.components.AstoScanBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    actions: SettingsActions,
) {
    var themeDialog by rememberSaveable { mutableStateOf(false) }
    var filterDialog by rememberSaveable { mutableStateOf(false) }
    var formatDialog by rememberSaveable { mutableStateOf(false) }
    var qualityDialog by rememberSaveable { mutableStateOf(false) }
    var paperDialog by rememberSaveable { mutableStateOf(false) }
    var marginDialog by rememberSaveable { mutableStateOf(false) }
    var filenameDialog by rememberSaveable { mutableStateOf(false) }
    var jpegDialog by rememberSaveable { mutableStateOf(false) }
    var privacyDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.settings)) })
        },
        bottomBar = { AstoScanBottomBar(AppTab.SETTINGS) { actions.onTabSelected(it) } },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_appearance))
            SettingsCard {
                ChoiceItem(
                    icon = Icons.Default.DarkMode,
                    title = stringResource(R.string.settings_theme),
                    value = uiState.appearance.themeMode.label(),
                    onClick = { themeDialog = true },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider()
                    SwitchItem(
                        icon = Icons.Default.Palette,
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(R.string.settings_dynamic_color_desc),
                        checked = uiState.appearance.dynamicColor,
                        onCheckedChange = actions.onDynamicColorChange,
                    )
                }
            }

            SectionTitle(stringResource(R.string.settings_scan))
            SettingsCard {
                ChoiceItem(
                    icon = Icons.Default.Description,
                    title = stringResource(R.string.settings_default_filter),
                    value = LocalResources.current.getString(uiState.defaultColorMode.labelResource),
                    onClick = { filterDialog = true },
                )
            }

            SectionTitle(stringResource(R.string.settings_export))
            SettingsCard {
                ChoiceItem(
                    icon = Icons.Default.PictureAsPdf,
                    title = stringResource(R.string.settings_export_format),
                    value = uiState.export.format.label(),
                    onClick = { formatDialog = true },
                )
                HorizontalDivider()
                ChoiceItem(
                    icon = Icons.Default.Description,
                    title = stringResource(R.string.settings_export_quality),
                    value = uiState.export.quality.label(),
                    onClick = { qualityDialog = true },
                )
                HorizontalDivider()
                ChoiceItem(
                    icon = Icons.Default.PictureAsPdf,
                    title = stringResource(R.string.settings_pdf_paper_size),
                    value = uiState.export.paperSize.label(),
                    onClick = { paperDialog = true },
                )
                HorizontalDivider()
                ChoiceItem(
                    icon = Icons.Default.PictureAsPdf,
                    title = stringResource(R.string.settings_pdf_margin),
                    value = stringResource(R.string.export_margin_value, uiState.export.marginMm.toInt()),
                    onClick = { marginDialog = true },
                )
                HorizontalDivider()
                SwitchItem(
                    icon = Icons.Default.PictureAsPdf,
                    title = stringResource(R.string.settings_pdf_landscape),
                    subtitle = null,
                    checked = uiState.export.landscape,
                    onCheckedChange = actions.onLandscapeChange,
                )
                HorizontalDivider()
                SwitchItem(
                    icon = Icons.Default.TextFields,
                    title = stringResource(R.string.settings_include_ocr),
                    subtitle = stringResource(R.string.export_include_ocr_desc),
                    checked = uiState.export.includeOcr,
                    onCheckedChange = actions.onIncludeOcrChange,
                )
                HorizontalDivider()
                ChoiceItem(
                    icon = Icons.Default.Description,
                    title = stringResource(R.string.settings_jpeg_quality),
                    value = "${uiState.export.jpegQuality}",
                    onClick = { jpegDialog = true },
                )
                HorizontalDivider()
                ChoiceItem(
                    icon = Icons.Default.Description,
                    title = stringResource(R.string.settings_default_filename),
                    value = uiState.export.filenameStyle.filename(),
                    onClick = { filenameDialog = true },
                )
                HorizontalDivider()
                ListItem(
                    leadingContent = { Icon(Icons.Default.Folder, contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.settings_export_directory)) },
                    supportingContent = {
                        Text(
                            text = uiState.export.dirName
                                ?: stringResource(R.string.download_dirname),
                            color = if (uiState.export.dirUri != null && uiState.export.dirName == null)
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    },
                    modifier = Modifier.clickable(onClick = actions.onChooseDirectory),
                )
                if (uiState.export.dirUri != null) {
                    TextButton(
                        onClick = actions.onResetExportDirectory,
                        modifier = Modifier.padding(start = 12.dp),
                    ) {
                        Text(stringResource(R.string.settings_reset_to_default))
                    }
                }
            }

            SectionTitle(stringResource(R.string.settings_ocr))
            SettingsCard {
                ListItem(
                    leadingContent = { Icon(Icons.Default.Translate, contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.settings_ocr_languages)) },
                    supportingContent = {
                        Text(
                            uiState.enabledOcrLanguages
                                .sorted()
                                .joinToString(" • ")
                                .ifEmpty { stringResource(R.string.settings_ocr_languages_disabled) }
                        )
                    },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    },
                    modifier = Modifier.clickable(onClick = actions.onOcrLanguagesClick),
                )
            }

            SectionTitle(stringResource(R.string.settings_privacy))
            SettingsCard {
                ListItem(
                    leadingContent = { Icon(Icons.Default.Lock, contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.settings_privacy)) },
                    supportingContent = {
                        Text(stringResource(R.string.settings_privacy_summary))
                    },
                    trailingContent = {
                        TextButton(onClick = { privacyDialog = true }) {
                            Text(stringResource(R.string.settings_privacy_details))
                        }
                    },
                )
            }

            SectionTitle(stringResource(R.string.settings_about))
            SettingsCard {
                ListItem(
                    leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.settings_about_app)) },
                    supportingContent = {
                        Text("${stringResource(R.string.settings_version)} ${actions.versionName}")
                    },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    },
                    modifier = Modifier.clickable(onClick = actions.onAboutClick),
                )
                HorizontalDivider()
                ListItem(
                    leadingContent = { Icon(Icons.Default.Description, contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.settings_licenses)) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    },
                    modifier = Modifier.clickable(onClick = actions.onLicensesClick),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    ChoiceDialog(
        open = themeDialog,
        title = stringResource(R.string.settings_theme),
        entries = ThemeMode.entries,
        current = uiState.appearance.themeMode,
        label = { it.label() },
        onDismiss = { themeDialog = false },
        onSelect = {
            actions.onThemeSelected(it)
            themeDialog = false
        },
    )
    ChoiceDialog(
        open = filterDialog,
        title = stringResource(R.string.settings_default_filter),
        entries = DefaultColorMode.entries,
        current = uiState.defaultColorMode,
        label = { LocalResources.current.getString(it.labelResource) },
        onDismiss = { filterDialog = false },
        onSelect = {
            actions.onFilterSelected(it)
            filterDialog = false
        },
    )
    ChoiceDialog(
        open = formatDialog,
        title = stringResource(R.string.settings_export_format),
        entries = ExportFormat.entries,
        current = uiState.export.format,
        label = { it.label() },
        onDismiss = { formatDialog = false },
        onSelect = {
            actions.onExportFormatSelected(it)
            formatDialog = false
        },
    )
    ChoiceDialog(
        open = qualityDialog,
        title = stringResource(R.string.settings_export_quality),
        entries = ExportQuality.entries.reversed(),
        current = uiState.export.quality,
        label = { it.label() },
        onDismiss = { qualityDialog = false },
        onSelect = {
            actions.onExportQualitySelected(it)
            qualityDialog = false
        },
    )
    ChoiceDialog(
        open = paperDialog,
        title = stringResource(R.string.settings_pdf_paper_size),
        entries = PaperSize.entries,
        current = uiState.export.paperSize,
        label = { it.label() },
        onDismiss = { paperDialog = false },
        onSelect = {
            actions.onPaperSizeSelected(it)
            paperDialog = false
        },
    )
    ChoiceDialog(
        open = marginDialog,
        title = stringResource(R.string.settings_pdf_margin),
        entries = listOf(0f, 5f, 10f, 15f, 20f),
        current = uiState.export.marginMm,
        label = { stringResource(R.string.export_margin_value, it.toInt()) },
        onDismiss = { marginDialog = false },
        onSelect = {
            actions.onMarginSelected(it)
            marginDialog = false
        },
    )
    ChoiceDialog(
        open = filenameDialog,
        title = stringResource(R.string.settings_default_filename),
        entries = DefaultFilenameStyle.entries,
        current = uiState.export.filenameStyle,
        label = { it.filename() },
        onDismiss = { filenameDialog = false },
        onSelect = {
            actions.onFilenameStyleSelected(it)
            filenameDialog = false
        },
    )
    JpegQualityDialog(
        open = jpegDialog,
        initial = uiState.export.jpegQuality,
        onDismiss = { jpegDialog = false },
        onConfirm = {
            actions.onJpegQualityChange(it)
            jpegDialog = false
        },
    )
    PrivacyDialog(open = privacyDialog, onDismiss = { privacyDialog = false })
}

data class SettingsActions(
    val onTabSelected: (AppTab) -> Unit,
    val onDynamicColorChange: (Boolean) -> Unit,
    val onLandscapeChange: (Boolean) -> Unit,
    val onIncludeOcrChange: (Boolean) -> Unit,
    val onJpegQualityChange: (Int) -> Unit,
    val onChooseDirectory: () -> Unit,
    val onResetExportDirectory: () -> Unit,
    val onOcrLanguagesClick: () -> Unit,
    val onAboutClick: () -> Unit,
    val onLicensesClick: () -> Unit,
    val onThemeSelected: (ThemeMode) -> Unit,
    val onFilterSelected: (DefaultColorMode) -> Unit,
    val onExportFormatSelected: (ExportFormat) -> Unit,
    val onExportQualitySelected: (ExportQuality) -> Unit,
    val onPaperSizeSelected: (PaperSize) -> Unit,
    val onMarginSelected: (Float) -> Unit,
    val onFilenameStyleSelected: (DefaultFilenameStyle) -> Unit,
    val versionName: String,
)

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

@Composable
private fun ChoiceItem(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun SwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        modifier = Modifier.clickable { onCheckedChange(!checked) },
    )
}

@Composable
private fun <T> ChoiceDialog(
    open: Boolean,
    title: String,
    entries: List<T>,
    current: T,
    label: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    if (!open) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                entries.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(entry) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = entry == current,
                            onClick = { onSelect(entry) },
                        )
                        Text(
                            text = label(entry),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {},
    )
}

@Composable
private fun JpegQualityDialog(
    open: Boolean,
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    if (!open) return
    var value by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_jpeg_quality)) },
        text = {
            Column {
                Text("$value")
                Slider(
                    value = value.toFloat(),
                    onValueChange = { value = it.toInt() },
                    valueRange = 30f..100f,
                    steps = 69,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun PrivacyDialog(open: Boolean, onDismiss: () -> Unit) {
    if (!open) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.privacy_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.privacy_body))
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.privacy_permissions),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(stringResource(R.string.privacy_camera_permission))
                Text(stringResource(R.string.privacy_internet_permission))
                Text(stringResource(R.string.privacy_storage_permission))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

@Composable
fun ThemeMode.label(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }
)

@Composable
fun ExportFormat.label(): String = stringResource(
    when (this) {
        ExportFormat.PDF -> R.string.export_format_pdf
        ExportFormat.PNG -> R.string.export_format_png
        ExportFormat.JPEG -> R.string.export_format_jpeg
        ExportFormat.ZIP -> R.string.export_format_zip
    }
)

@Composable
fun ExportQuality.label(): String = stringResource(
    when (this) {
        ExportQuality.LOW -> R.string.export_quality_low
        ExportQuality.BALANCED -> R.string.export_quality_balanced
        ExportQuality.HIGH -> R.string.export_quality_high
    }
)

@Composable
fun PaperSize.label(): String = stringResource(
    when (this) {
        PaperSize.AUTO -> R.string.export_paper_auto
        PaperSize.A4 -> R.string.export_paper_a4
        PaperSize.A5 -> R.string.export_paper_a5
        PaperSize.LETTER -> R.string.export_paper_letter
    }
)
