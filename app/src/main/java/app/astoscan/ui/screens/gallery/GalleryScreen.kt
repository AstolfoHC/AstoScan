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
package app.astoscan.ui.screens.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.astoscan.R
import app.astoscan.data.db.FolderEntity
import app.astoscan.data.db.ScannedDocument
import app.astoscan.ui.components.AppTab
import app.astoscan.ui.components.AstoScanBottomBar
import app.astoscan.ui.components.DocumentThumbnail
import app.astoscan.ui.components.EmptyState
import app.astoscan.ui.components.formatFileSize

data class GalleryActions(
    val onOpenDocument: (String) -> Unit,
    val onScan: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onSortChange: (GallerySort) -> Unit,
    val onToggleViewMode: () -> Unit,
    val onToggleFavoriteFilter: () -> Unit,
    val onSelectFolder: (Long?) -> Unit,
    val onToggleSelection: (String) -> Unit,
    val onSelectAll: () -> Unit,
    val onClearSelection: () -> Unit,
    val onDeleteSelected: () -> Unit,
    val onDuplicateSelected: () -> Unit,
    val onFavoriteSelected: (Boolean) -> Unit,
    val onMoveSelected: (Long?, String?) -> Unit,
    val onShareSelected: () -> Unit,
    val onExportSelected: () -> Unit,
    val onRename: (String, String) -> Unit,
    val onDelete: (String) -> Unit,
    val onDuplicate: (String) -> Unit,
    val onToggleFavorite: (String) -> Unit,
    val onShare: (String) -> Unit,
    val onExport: (String) -> Unit,
    val onCreateFolder: (String) -> Unit,
    val onRenameFolder: (Long, String) -> Unit,
    val onDeleteFolder: (Long) -> Unit,
    val onTabSelected: (AppTab) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    uiState: GalleryUiState,
    actions: GalleryActions,
) {
    var renameDocument by remember { mutableStateOf<ScannedDocument?>(null) }
    var deleteDocument by remember { mutableStateOf<ScannedDocument?>(null) }
    var moveSelection by rememberSaveable { mutableStateOf(false) }
    var showNewFolder by rememberSaveable { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
    var folderToDelete by remember { mutableStateOf<FolderEntity?>(null) }
    var showDeleteSelection by rememberSaveable { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            if (!uiState.isSelectionMode) {
                AstoScanBottomBar(AppTab.GALLERY, actions.onTabSelected)
            }
        },
        floatingActionButton = {
            if (!uiState.isSelectionMode) {
                FloatingActionButton(onClick = actions.onScan) {
                    Icon(Icons.Default.DocumentScanner, contentDescription = stringResource(R.string.home_scan))
                }
            }
        },
        topBar = {
            if (uiState.isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(stringResource(R.string.gallery_selected, uiState.selection.size))
                    },
                    navigationIcon = {
                        IconButton(onClick = actions.onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    },
                    actions = {
                        IconButton(onClick = actions.onSelectAll) {
                            Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.gallery_select_all))
                        }
                        IconButton(onClick = {
                            actions.onFavoriteSelected(
                                uiState.selectedDocuments.any { !it.isFavorite }
                            )
                        }) {
                            Icon(Icons.Default.FavoriteBorder, contentDescription = stringResource(R.string.gallery_add_favorite))
                        }
                        IconButton(onClick = { moveSelection = true }) {
                            Icon(Icons.Default.DriveFileMove, contentDescription = stringResource(R.string.gallery_move_to_folder))
                        }
                        IconButton(onClick = actions.onShareSelected) {
                            Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share))
                        }
                        IconButton(onClick = actions.onExportSelected) {
                            Icon(Icons.Default.FileDownload, contentDescription = stringResource(R.string.export))
                        }
                        IconButton(onClick = actions.onDuplicateSelected) {
                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.duplicate))
                        }
                        IconButton(onClick = { showDeleteSelection = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    },
                )
            } else {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.nav_gallery),
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        actions = {
                            IconButton(onClick = actions.onToggleViewMode) {
                                Icon(
                                    if (uiState.viewMode == GalleryViewMode.GRID) Icons.Default.ViewList
                                    else Icons.Default.GridView,
                                    contentDescription = stringResource(
                                        if (uiState.viewMode == GalleryViewMode.GRID)
                                            R.string.gallery_view_list
                                        else R.string.gallery_view_grid
                                    ),
                                )
                            }
                            Box {
                                IconButton(onClick = { sortExpanded = true }) {
                                    Icon(Icons.Default.Sort, contentDescription = stringResource(R.string.gallery_sort))
                                }
                                SortMenu(
                                    expanded = sortExpanded,
                                    current = uiState.sort,
                                    onDismiss = { sortExpanded = false },
                                    onSelect = {
                                        sortExpanded = false
                                        actions.onSortChange(it)
                                    },
                                )
                            }
                        },
                    )
                    SearchField(
                        query = uiState.query,
                        onQueryChange = actions.onQueryChange,
                    )
                    FolderRow(
                        folders = uiState.folders,
                        selectedFolderId = uiState.selectedFolderId,
                        favoritesOnly = uiState.favoritesOnly,
                        onSelectFolder = actions.onSelectFolder,
                        onToggleFavorites = actions.onToggleFavoriteFilter,
                        onNewFolder = { showNewFolder = true },
                        onRenameFolder = { folderToRename = it },
                        onDeleteFolder = { folderToDelete = it },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                uiState.isLoading -> Unit
                uiState.filteredDocuments.isEmpty() && uiState.documents.isEmpty() -> EmptyState(
                    title = stringResource(R.string.gallery_empty_title),
                    message = stringResource(R.string.gallery_empty_message),
                    modifier = Modifier.align(Alignment.Center),
                )
                uiState.filteredDocuments.isEmpty() -> EmptyState(
                    title = stringResource(R.string.gallery_no_results),
                    message = stringResource(R.string.gallery_search),
                    modifier = Modifier.align(Alignment.Center),
                )
                uiState.viewMode == GalleryViewMode.GRID -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(uiState.filteredDocuments, key = { it.id }) { document ->
                        DocumentGridCard(
                            document = document,
                            selected = document.id in uiState.selection,
                            selectionMode = uiState.isSelectionMode,
                            onClick = {
                                if (uiState.isSelectionMode) actions.onToggleSelection(document.id)
                                else actions.onOpenDocument(document.id)
                            },
                            onLongClick = { actions.onToggleSelection(document.id) },
                            onRename = { renameDocument = document },
                            onDelete = { deleteDocument = document },
                            onDuplicate = { actions.onDuplicate(document.id) },
                            onToggleFavorite = { actions.onToggleFavorite(document.id) },
                            onShare = { actions.onShare(document.id) },
                            onExport = { actions.onExport(document.id) },
                        )
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(uiState.filteredDocuments, key = { it.id }) { document ->
                        DocumentListRow(
                            document = document,
                            selected = document.id in uiState.selection,
                            selectionMode = uiState.isSelectionMode,
                            onClick = {
                                if (uiState.isSelectionMode) actions.onToggleSelection(document.id)
                                else actions.onOpenDocument(document.id)
                            },
                            onLongClick = { actions.onToggleSelection(document.id) },
                            onRename = { renameDocument = document },
                            onDelete = { deleteDocument = document },
                            onDuplicate = { actions.onDuplicate(document.id) },
                            onToggleFavorite = { actions.onToggleFavorite(document.id) },
                            onShare = { actions.onShare(document.id) },
                            onExport = { actions.onExport(document.id) },
                        )
                    }
                }
            }
        }
    }

    renameDocument?.let { document ->
        TextInputDialog(
            title = stringResource(R.string.gallery_rename_document),
            label = stringResource(R.string.gallery_document_name),
            initial = document.name,
            onDismiss = { renameDocument = null },
            onConfirm = {
                actions.onRename(document.id, it)
                renameDocument = null
            },
        )
    }

    deleteDocument?.let { document ->
        ConfirmDialog(
            title = stringResource(R.string.gallery_delete_document_title),
            message = stringResource(R.string.gallery_delete_document_message),
            onDismiss = { deleteDocument = null },
            onConfirm = {
                actions.onDelete(document.id)
                deleteDocument = null
            },
        )
    }

    if (showDeleteSelection) {
        ConfirmDialog(
            title = stringResource(R.string.gallery_delete_documents_title),
            message = stringResource(R.string.gallery_delete_documents_message, uiState.selection.size),
            onDismiss = { showDeleteSelection = false },
            onConfirm = {
                actions.onDeleteSelected()
                showDeleteSelection = false
            },
        )
    }

    if (moveSelection) {
        FolderPickerDialog(
            folders = uiState.folders,
            onDismiss = { moveSelection = false },
            onSelect = { folder ->
                actions.onMoveSelected(folder?.id, folder?.name)
                moveSelection = false
            },
        )
    }

    if (showNewFolder) {
        TextInputDialog(
            title = stringResource(R.string.gallery_new_folder),
            label = stringResource(R.string.gallery_folder_name),
            initial = "",
            onDismiss = { showNewFolder = false },
            onConfirm = {
                actions.onCreateFolder(it)
                showNewFolder = false
            },
        )
    }

    folderToRename?.let { folder ->
        TextInputDialog(
            title = stringResource(R.string.gallery_rename_folder),
            label = stringResource(R.string.gallery_folder_name),
            initial = folder.name,
            onDismiss = { folderToRename = null },
            onConfirm = {
                actions.onRenameFolder(folder.id, it)
                folderToRename = null
            },
        )
    }

    folderToDelete?.let { folder ->
        ConfirmDialog(
            title = stringResource(R.string.gallery_delete_folder),
            message = stringResource(R.string.gallery_delete_folder_message),
            onDismiss = { folderToDelete = null },
            onConfirm = {
                actions.onDeleteFolder(folder.id)
                folderToDelete = null
            },
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.gallery_search)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun FolderRow(
    folders: List<FolderEntity>,
    selectedFolderId: Long?,
    favoritesOnly: Boolean,
    onSelectFolder: (Long?) -> Unit,
    onToggleFavorites: () -> Unit,
    onNewFolder: () -> Unit,
    onRenameFolder: (FolderEntity) -> Unit,
    onDeleteFolder: (FolderEntity) -> Unit,
) {
    var folderMenu by remember { mutableStateOf<FolderEntity?>(null) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            FilterChip(
                selected = selectedFolderId == null && !favoritesOnly,
                onClick = {
                    onSelectFolder(null)
                },
                label = { Text(stringResource(R.string.gallery_all)) },
            )
        }
        item {
            FilterChip(
                selected = favoritesOnly,
                onClick = onToggleFavorites,
                label = { Text(stringResource(R.string.gallery_favorites)) },
                leadingIcon = {
                    Icon(
                        if (favoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
        items(folders, key = { it.id }) { folder ->
            Box {
                FilterChip(
                    selected = selectedFolderId == folder.id,
                    onClick = { onSelectFolder(folder.id) },
                    label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .combinedClickable(
                            onClick = { onSelectFolder(folder.id) },
                            onLongClick = { folderMenu = folder },
                        )
                )
                DropdownMenu(
                    expanded = folderMenu?.id == folder.id,
                    onDismissRequest = { folderMenu = null },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.gallery_rename_folder)) },
                        onClick = {
                            folderMenu = null
                            onRenameFolder(folder)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.gallery_delete_folder)) },
                        onClick = {
                            folderMenu = null
                            onDeleteFolder(folder)
                        },
                    )
                }
            }
        }
        item {
            AssistChip(
                onClick = onNewFolder,
                label = { Text(stringResource(R.string.gallery_new_folder)) },
                leadingIcon = {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                },
            )
        }
    }
}

@Composable
private fun SortMenu(
    expanded: Boolean,
    current: GallerySort,
    onDismiss: () -> Unit,
    onSelect: (GallerySort) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        GallerySort.entries.forEach { sort ->
            DropdownMenuItem(
                text = { Text(sort.label()) },
                trailingIcon = {
                    if (sort == current) Icon(Icons.Default.CheckCircle, contentDescription = null)
                },
                onClick = { onSelect(sort) },
            )
        }
    }
}

@Composable
private fun GallerySort.label(): String = stringResource(
    when (this) {
        GallerySort.DATE_DESC -> R.string.gallery_sort_date_desc
        GallerySort.DATE_ASC -> R.string.gallery_sort_date_asc
        GallerySort.NAME_ASC -> R.string.gallery_sort_name_asc
        GallerySort.NAME_DESC -> R.string.gallery_sort_name_desc
        GallerySort.SIZE_DESC -> R.string.gallery_sort_size_desc
        GallerySort.MODIFIED_DESC -> R.string.gallery_sort_modified_desc
    }
)

@Composable
private fun DocumentGridCard(
    document: ScannedDocument,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box {
            DocumentThumbnail(
                file = document.coverFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
            )
            if (selected) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                        .size(26.dp),
                )
            } else if (!selectionMode) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f), CircleShape)
                        .size(32.dp),
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.gallery_document_actions),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (document.isFavorite) {
                Icon(
                    Icons.Default.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(18.dp),
                )
            }
            DocumentMenu(
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
                onRename = onRename,
                onDelete = onDelete,
                onDuplicate = onDuplicate,
                onToggleFavorite = onToggleFavorite,
                onShare = onShare,
                onExport = onExport,
            )
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                document.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    androidx.compose.ui.platform.LocalResources.current.getQuantityString(
                        R.plurals.page_count, document.pageCount, document.pageCount
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    " · ${formatFileSize(context, document.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DocumentListRow(
    document: ScannedDocument,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                DocumentThumbnail(
                    file = document.coverFile,
                    modifier = Modifier
                        .size(52.dp, 68.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                if (selected) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    document.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        androidx.compose.ui.platform.LocalResources.current.getQuantityString(
                            R.plurals.page_count, document.pageCount, document.pageCount
                        ),
                        formatFileSize(context, document.sizeBytes),
                        document.folderName,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (document.isFavorite) {
                Icon(
                    Icons.Default.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (!selectionMode) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.gallery_document_actions))
                    }
                    DocumentMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onRename = onRename,
                        onDelete = onDelete,
                        onDuplicate = onDuplicate,
                        onToggleFavorite = onToggleFavorite,
                        onShare = onShare,
                        onExport = onExport,
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.rename)) },
            onClick = {
                onDismiss()
                onRename()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.duplicate)) },
            onClick = {
                onDismiss()
                onDuplicate()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.share)) },
            onClick = {
                onDismiss()
                onShare()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.export)) },
            onClick = {
                onDismiss()
                onExport()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.favorite_add_or_remove)) },
            onClick = {
                onDismiss()
                onToggleFavorite()
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by rememberSaveable(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value) },
                enabled = value.isNotBlank(),
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.yes), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun FolderPickerDialog(
    folders: List<FolderEntity>,
    onDismiss: () -> Unit,
    onSelect: (FolderEntity?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gallery_move_to_folder)) },
        text = {
            LazyColumn {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(null) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.gallery_no_folder))
                    }
                }
                items(folders, key = { it.id }) { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(folder) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Folder, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(folder.name)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
