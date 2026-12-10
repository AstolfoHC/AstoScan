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
package app.astoscan.ui.screens.document

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.astoscan.R
import app.astoscan.ui.Navigation
import app.astoscan.ui.components.CommonPageListState
import app.astoscan.ui.components.ConfirmationDialog
import app.astoscan.ui.components.CommonPageList
import app.astoscan.imageprocessing.ColorMode
import net.engawapg.lib.zoomable.ZoomState
import net.engawapg.lib.zoomable.zoomable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentScreen(
    uiState: DocumentUiState,
    documentName: String?,
    isSaved: Boolean,
    isFavorite: Boolean,
    navigation: Navigation,
    onSaveClick: () -> Unit,
    onExportClick: () -> Unit,
    onAddPageClick: () -> Unit,
    onDeleteImage: () -> Unit,
    onRotateImage: (Boolean) -> Unit,
    onColorModeSelected: (ColorMode) -> Unit,
    onCropClick: () -> Unit,
    onPageReorder: (String, Int) -> Unit,
    onPageSelected: (Int) -> Unit,
    onRenameClick: () -> Unit,
    onExtractTextClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteDocumentClick: () -> Unit,
    onDiscardClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val showDeletePageDialog = rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    val document = uiState.document
    val currentPageIndex = uiState.currentPageIndex
    BackHandler { navigation.back() }

    val listState = rememberLazyListState()
    LaunchedEffect(currentPageIndex) {
        listState.scrollToItem(currentPageIndex)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = documentName ?: stringResource(R.string.editor_new_document),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                R.string.editor_page_of,
                                if (document.isEmpty()) 0 else currentPageIndex + 1,
                                document.pageCount(),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = navigation.back) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (!isSaved) {
                        IconButton(onClick = onSaveClick) {
                            Icon(Icons.Default.Save, contentDescription = stringResource(R.string.editor_save_to_gallery))
                        }
                    } else {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = stringResource(R.string.gallery_favorites),
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.editor_more_actions))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (isSaved) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.rename)) },
                                    onClick = {
                                        menuExpanded = false
                                        onRenameClick()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.editor_extract_text)) },
                                    onClick = {
                                        menuExpanded = false
                                        onExtractTextClick()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share)) },
                                onClick = {
                                    menuExpanded = false
                                    onShareClick()
                                },
                            )
                            if (isSaved) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.delete),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteDocumentClick()
                                    },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.editor_discard),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDiscardClick()
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                CommonPageList(
                    CommonPageListState(
                        document = document,
                        onPageClick = { index -> onPageSelected(index) },
                        onPageReorder = onPageReorder,
                        listState = listState,
                        showPageNumbers = true,
                        currentPageIndex = currentPageIndex,
                    ),
                    modifier = if (isLandscape)
                        Modifier.fillMaxWidth().height(120.dp)
                    else Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    OutlinedButton(onClick = onAddPageClick) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.add_page))
                    }
                    Button(onClick = onExportClick) {
                        Icon(Icons.Default.Done, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.export))
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            DocumentPreview(
                uiState = uiState,
                onDeleteImage = { showDeletePageDialog.value = true },
                onRotateImage = onRotateImage,
                onColorModeSelected = onColorModeSelected,
                onCropClick = onCropClick,
            )
            if (showDeletePageDialog.value) {
                ConfirmationDialog(
                    title = stringResource(R.string.delete_page),
                    message = stringResource(R.string.delete_page_warning),
                    showDialog = showDeletePageDialog,
                ) { onDeleteImage() }
            }
        }
    }
}

@Composable
private fun DocumentPreview(
    uiState: DocumentUiState,
    onDeleteImage: () -> Unit,
    onRotateImage: (Boolean) -> Unit,
    onColorModeSelected: (ColorMode) -> Unit,
    onCropClick: () -> Unit,
) {
    val currentPageIndex = uiState.currentPageIndex
    val document = uiState.document
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        val bitmap = uiState.currentPage?.bitmap
        val pageKey = uiState.currentPage?.key
        if (bitmap != null && pageKey != null) {
            val imageBitmap = bitmap.asImageBitmap()
            val zoomState = remember(pageKey) {
                ZoomState(contentSize = Size(bitmap.width.toFloat(), bitmap.height.toFloat()))
            }
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 56.dp)
                    .padding(horizontal = 8.dp)
                    .zoomable(zoomState),
            )
        }
        if (uiState.currentPage?.isLoading ?: false) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
        EditButtons(
            uiState = uiState,
            onColorModeSelected = onColorModeSelected,
            onCropClick = onCropClick,
            modifier = Modifier.align(Alignment.BottomStart),
        )
        RotationButtons(onRotateImage, Modifier.align(Alignment.BottomCenter))
        FilledIconButton(
            onClick = onDeleteImage,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete_page))
        }
        Text(
            "${currentPageIndex + 1} / ${document.pageCount()}",
            color = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(8.dp)
                .background(
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun RotationButtons(
    onRotateImage: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // RotateLeft on the left, RotateRight on the right: for both LTR and RTL languages
    androidx.compose.runtime.CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr
    ) {
        Row(modifier = modifier.padding(8.dp)) {
            EditIconButton(
                icon = Icons.Default.RotateLeft,
                description = stringResource(R.string.rotate_left),
                onClick = { onRotateImage(false) },
            )
            Spacer(Modifier.width(8.dp))
            EditIconButton(
                icon = Icons.Default.RotateRight,
                description = stringResource(R.string.rotate_right),
                onClick = { onRotateImage(true) },
            )
        }
    }
}

@Composable
fun EditButtons(
    uiState: DocumentUiState,
    onColorModeSelected: (ColorMode) -> Unit,
    onCropClick: () -> Unit,
    modifier: Modifier,
) {
    Row(modifier = modifier.padding(8.dp)) {
        uiState.currentPage?.colorMode?.let {
            ColorModeButton(
                currentColorMode = it,
                onColorModeSelected = onColorModeSelected,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (uiState.currentPage?.canBeCropped ?: false) {
            EditIconButton(
                icon = Icons.Default.Crop,
                description = stringResource(R.string.crop),
                onClick = onCropClick,
            )
        }
    }
}

@Composable
private fun EditIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
fun ColorModeButton(
    currentColorMode: ColorMode,
    onColorModeSelected: (ColorMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        EditIconButton(
            icon = Icons.Default.AutoFixHigh,
            description = stringResource(R.string.color_mode),
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ColorMode.entries.forEach { colorMode ->
                DropdownMenuItem(
                    text = { Text(stringResource(colorMode.labelResource)) },
                    onClick = {
                        onColorModeSelected(colorMode)
                        expanded = false
                    },
                    trailingIcon = {
                        if (currentColorMode == colorMode) {
                            Icon(Icons.Default.Check, contentDescription = null)
                        }
                    },
                )
            }
        }
    }
}

val ColorMode.labelResource: Int
    get() = when (this) {
        ColorMode.ORIGINAL -> R.string.color_mode_original
        ColorMode.COLOR -> R.string.color_mode_color
        ColorMode.GRAYSCALE -> R.string.color_mode_grayscale
        ColorMode.BLACK_AND_WHITE -> R.string.color_mode_black_and_white
    }
