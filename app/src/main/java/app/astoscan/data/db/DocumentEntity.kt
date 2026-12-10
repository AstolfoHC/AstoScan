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
package app.astoscan.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Metadata of a saved scan. The pages themselves live in
 * `filesDir/documents/<id>/` and are described by the document.json file
 * written by the scanning session.
 */
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val modifiedAt: Long,
    val pageCount: Int,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val coverPath: String? = null,
    val sizeBytes: Long = 0,
    val ocrText: String? = null,
    val lastExportFormat: String? = null,
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

/** Document plus the name of its folder, as displayed by the gallery. */
data class ScannedDocument(
    val entity: DocumentEntity,
    val folderName: String?,
    val coverFile: java.io.File? = null,
) {
    val id get() = entity.id
    val name get() = entity.name
    val pageCount get() = entity.pageCount
    val isFavorite get() = entity.isFavorite
    val modifiedAt get() = entity.modifiedAt
    val createdAt get() = entity.createdAt
    val sizeBytes get() = entity.sizeBytes
    val coverPath get() = entity.coverPath
    val folderId get() = entity.folderId
    val ocrText get() = entity.ocrText
}
