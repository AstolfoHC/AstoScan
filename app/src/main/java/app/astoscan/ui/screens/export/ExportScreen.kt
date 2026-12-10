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
package app.astoscan.ui.screens.export

import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.astoscan.R
import app.astoscan.domain.ExportQuality
import app.astoscan.domain.export.ExportFormat
import app.astoscan.domain.export.PaperSize
import app.astoscan.ui.Navigation
import app.astoscan.ui.components.BackButton
import app.astoscan.ui.components.formatFileSize
import app.astoscan.ui.screens.gallery.ConfirmDialog
import app.astoscan.ui.screens.settings.label
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    uiState: ExportUiState,
    navigation: Navigation,
    onFormatChange: (ExportFormat) -> Unit,
    onQualityChange: (ExportQuality) -> Unit,
    onJpegQualityChange: (Int) -> Unit,
    onPaperSizeChange: (PaperSize) -> Unit,
    onMarginChange: (Float) -> Unit,
    onLandscapeChange: (Boolean) -> Unit,
    onIncludeOcrChange: (Boolean) -> Unit,
    onFilenameChange: (String) -> Unit,
    onPagesChange: (Set<Int>?) -> Unit,
    onGenerate: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onFinish: () -> Unit,
) {
    BackHandler { navigation.back() }
    var showPagesDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.export_title)) },
                navigationIcon = { BackButton(navigation.back) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SummaryCard(uiState)

            ExportOptionsCard(
                uiState = uiState,
                onFormatChange = onFormatChange,
                onQualityChange = onQualityChange,
                onJpegQualityChange = onJpegQualityChange,
                onPaperSizeChange = onPaperSizeChange,
                onMarginChange = onMarginChange,
                onLandscapeChange = onLandscapeChange,
                onIncludeOcrChange = onIncludeOcrChange,
                onFilenameChange = onFilenameChange,
                onChoosePages = { showPagesDialog = true },
            )

            if (uiState.isGenerating || !uiState.hasResult) {
                Button(
                    onClick = onGenerate,
                    enabled = !uiState.isGenerating,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.export_generating))
                    } else {
                        Text(stringResource(R.string.export_generate))
                    }
                }
            }

            if (uiState.isGenerating) {
                val progress = uiState.progress
                if (progress != null) {
                    Column {
                        LinearProgressIndicator(
                            progress = { progress.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            stringResource(
                                R.string.export_progress,
                                progress.completedPages,
                                progress.totalPages,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            if (uiState.hasResult) {
                ResultCard(
                    uiState = uiState,
                    onShare = onShare,
                    onSave = onSave,
                )
                OutlinedButton(
                    onClick = onGenerate,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.export_regenerate))
                }
                OutlinedButton(
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Done, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.finish_scan))
                }
            }

            uiState.error?.let { ErrorCard(it) }
        }
    }

    if (showPagesDialog && uiState.pageCount > 0) {
        PagesDialog(
            pageCount = uiState.pageCount,
            selected = uiState.selectedPages,
            onDismiss = { showPagesDialog = false },
            onConfirm = {
                onPagesChange(it)
                showPagesDialog = false
            },
        )
    }
}

@Composable
private fun SummaryCard(uiState: ExportUiState) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = uiState.sourceName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (uiState.sourceCount > 1) {
                Text(
                    text = stringResource(R.string.export_multiple_zip_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = androidx.compose.ui.platform.LocalResources.current.getQuantityString(
                    R.plurals.page_count, uiState.pageCount, uiState.pageCount
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExportOptionsCard(
    uiState: ExportUiState,
    onFormatChange: (ExportFormat) -> Unit,
    onQualityChange: (ExportQuality) -> Unit,
    onJpegQualityChange: (Int) -> Unit,
    onPaperSizeChange: (PaperSize) -> Unit,
    onMarginChange: (Float) -> Unit,
    onLandscapeChange: (Boolean) -> Unit,
    onIncludeOcrChange: (Boolean) -> Unit,
    onFilenameChange: (String) -> Unit,
    onChoosePages: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.export_format), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportFormat.entries.forEach { format ->
                    FilterChip(
                        selected = uiState.format == format,
                        onClick = { onFormatChange(format) },
                        label = { Text(format.label()) },
                    )
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.export_quality), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportQuality.entries.forEach { quality ->
                    FilterChip(
                        selected = uiState.quality == quality,
                        onClick = { onQualityChange(quality) },
                        label = { Text(quality.label()) },
                    )
                }
            }

            when (uiState.format) {
                ExportFormat.PDF -> {
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.export_pdf_options),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stringResource(R.string.export_paper_size),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperSize.entries.forEach { paper ->
                            FilterChip(
                                selected = uiState.paperSize == paper,
                                onClick = { onPaperSizeChange(paper) },
                                label = { Text(paper.label()) },
                            )
                        }
                    }
                    if (uiState.paperSize != PaperSize.AUTO) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.export_orientation))
                            Spacer(Modifier.width(12.dp))
                            FilterChip(
                                selected = !uiState.landscape,
                                onClick = { onLandscapeChange(false) },
                                label = { Text(stringResource(R.string.export_portrait)) },
                            )
                            Spacer(Modifier.width(8.dp))
                            FilterChip(
                                selected = uiState.landscape,
                                onClick = { onLandscapeChange(true) },
                                label = { Text(stringResource(R.string.export_landscape)) },
                            )
                        }
                    }
                    Text(
                        "${stringResource(R.string.export_margin)}: ${uiState.marginMm.toInt()} mm",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = uiState.marginMm,
                        onValueChange = { onMarginChange(it) },
                        valueRange = 0f..20f,
                        steps = 3,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.export_include_ocr))
                            Text(
                                stringResource(R.string.export_include_ocr_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.includeOcr,
                            onCheckedChange = onIncludeOcrChange,
                        )
                    }
                }

                ExportFormat.JPEG -> {
                    HorizontalDivider()
                    Text(
                        "${stringResource(R.string.export_jpeg_quality)}: ${uiState.jpegQuality}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = uiState.jpegQuality.toFloat(),
                        onValueChange = { onJpegQualityChange(it.toInt()) },
                        valueRange = 30f..100f,
                        steps = 69,
                    )
                }

                ExportFormat.ZIP -> {
                    Text(
                        stringResource(R.string.export_zip_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                ExportFormat.PNG -> Unit
            }

            HorizontalDivider()
            OutlinedTextField(
                value = uiState.filename,
                onValueChange = onFilenameChange,
                label = { Text(stringResource(R.string.export_filename)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (uiState.sourceCount == 1 && uiState.pageCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.export_pages) + ": " +
                            (uiState.selectedPages?.size?.toString()
                                ?: stringResource(R.string.export_all_pages)),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onChoosePages) {
                        Text(stringResource(R.string.export_choose_pages))
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(
    uiState: ExportUiState,
    onShare: () -> Unit,
    onSave: () -> Unit,
) {
    val context = LocalContext.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.export_ready),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = uiState.result.joinToString("\n") { it.displayName },
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = stringResource(
                    if (uiState.result.size > 1) R.string.export_total_size else R.string.export_file_size,
                    formatFileSize(context, uiState.totalSize),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onShare, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.share))
                }
                OutlinedButton(
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                    enabled = !uiState.isSaving,
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Download, contentDescription = null)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.save))
                }
            }
            uiState.savedBundle?.let { bundle ->
                Text(
                    text = stringResource(
                        R.string.export_saved_to,
                        bundle.saveDir?.name ?: stringResource(R.string.download_dirname),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(error: ExportError) {
    val context = LocalContext.current
    val summary = when (error) {
        is ExportError.OnPrepareOrShare -> error.message
        is ExportError.OnSave -> stringResource(error.messageRes)
    }
    val details = when (error) {
        is ExportError.OnPrepareOrShare -> error.throwable.message
        is ExportError.OnSave -> error.throwable?.message
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(summary, color = MaterialTheme.colorScheme.onErrorContainer)
                if (details != null) {
                    Text(
                        details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                    )
                }
            }
            IconButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(
                    ClipData.newPlainText("AstoScan export error", "$summary\n\n$details")
                )
            }) {
                Text("⧉", color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
private fun PagesDialog(
    pageCount: Int,
    selected: Set<Int>?,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>?) -> Unit,
) {
    var selection by rememberSaveable {
        mutableStateOf(selected ?: (0 until pageCount).toSet())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_choose_pages)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = selection.size == pageCount,
                        onCheckedChange = {
                            selection = if (it) (0 until pageCount).toSet() else emptySet()
                        },
                    )
                    Text(stringResource(R.string.export_all_pages))
                }
                (0 until pageCount).forEach { index ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = index in selection,
                            onCheckedChange = { checked ->
                                selection = if (checked) selection + index else selection - index
                            },
                        )
                        Text(stringResource(R.string.editor_page_of, index + 1, pageCount))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(if (selection.size == pageCount) null else selection)
                },
                enabled = selection.isNotEmpty(),
            ) {
                Text(stringResource(R.string.apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Suppress("unused")
@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
