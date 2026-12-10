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
package app.astoscan.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import app.astoscan.data.db.AstoScanDatabase
import app.astoscan.data.db.DocumentEntity
import app.astoscan.data.db.FolderEntity
import app.astoscan.data.db.ScannedDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID

/**
 * Persists scanned documents: Room keeps the metadata, while pages and
 * sources stay on the file system under `filesDir/documents/<id>/`.
 */
class DocumentRepository(
    private val database: AstoScanDatabase,
    filesDir: File,
    private val logger: Logger,
) {
    private val documentDao = database.documentDao()
    private val folderDao = database.folderDao()
    private val json = Json { ignoreUnknownKeys = true }

    val documentsRoot: File = File(filesDir, "documents").apply { mkdirs() }

    val documents: Flow<List<ScannedDocument>> =
        combine(documentDao.observeAll(), folderDao.observeAll()) { documents, folders ->
            val folderNames = folders.associate { it.id to it.name }
            documents.map {
                ScannedDocument(
                    entity = it,
                    folderName = it.folderId?.let(folderNames::get),
                    coverFile = it.coverPath?.let { cover ->
                        File(documentDir(it.id), cover).takeIf(File::exists)
                    },
                )
            }
        }

    val folders: Flow<List<FolderEntity>> = folderDao.observeAll()

    fun documentDir(id: String): File = File(documentsRoot, id)

    fun coverFile(document: DocumentEntity): File? {
        val cover = document.coverPath ?: return null
        return File(documentDir(document.id), cover).takeIf { it.exists() }
    }

    suspend fun get(id: String): DocumentEntity? = withContext(Dispatchers.IO) {
        documentDao.get(id)
    }

    /**
     * Turns the current scanning session into a gallery document. The
     * session directory is moved, not copied, so no page is duplicated.
     */
    suspend fun importSession(sessionDir: File, name: String): DocumentEntity =
        withContext(Dispatchers.IO) {
            require(sessionDir.exists()) { "Session directory does not exist: $sessionDir" }
            val id = UUID.randomUUID().toString()
            val target = documentDir(id)
            target.parentFile?.mkdirs()
            if (!sessionDir.renameTo(target)) {
                sessionDir.copyRecursively(target, overwrite = true)
                sessionDir.deleteRecursively()
            }
            val now = System.currentTimeMillis()
            val entity = DocumentEntity(
                id = id,
                name = name.ifBlank { defaultName(now) },
                createdAt = now,
                modifiedAt = now,
                pageCount = readPageCount(target),
                coverPath = COVER_NAME,
                sizeBytes = directorySize(target),
            )
            generateCover(id)
            documentDao.upsert(entity.copy(coverPath = COVER_NAME.takeIf {
                File(target, COVER_NAME).exists()
            }))
            documentDao.get(id) ?: entity
        }

    suspend fun syncFromDirectory(id: String) = withContext(Dispatchers.IO) {
        val existing = documentDao.get(id) ?: return@withContext
        val dir = documentDir(id)
        if (!dir.exists()) {
            documentDao.deleteById(id)
            return@withContext
        }
        generateCover(id)
        documentDao.upsert(
            existing.copy(
                pageCount = readPageCount(dir),
                sizeBytes = directorySize(dir),
                modifiedAt = System.currentTimeMillis(),
                coverPath = COVER_NAME.takeIf { File(dir, COVER_NAME).exists() },
            )
        )
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        documentDao.deleteById(id)
        documentDir(id).deleteRecursively()
    }

    suspend fun deleteMany(ids: List<String>) = withContext(Dispatchers.IO) {
        ids.forEach { id ->
            documentDao.deleteById(id)
            documentDir(id).deleteRecursively()
        }
    }

    suspend fun duplicate(id: String): DocumentEntity? = withContext(Dispatchers.IO) {
        val original = documentDao.get(id) ?: return@withContext null
        val source = documentDir(id)
        if (!source.exists()) return@withContext null
        val newId = UUID.randomUUID().toString()
        val target = documentDir(newId)
        source.copyRecursively(target, overwrite = true)
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = newId,
            name = "${original.name} (${COPY_SUFFIX})",
            createdAt = now,
            modifiedAt = now,
        )
        documentDao.upsert(copy)
        copy
    }

    suspend fun rename(id: String, name: String) = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withContext
        val existing = documentDao.get(id) ?: return@withContext
        documentDao.upsert(existing.copy(name = trimmed, modifiedAt = System.currentTimeMillis()))
    }

    suspend fun setFavorite(ids: List<String>, favorite: Boolean) = withContext(Dispatchers.IO) {
        documentDao.setFavorite(ids, favorite)
    }

    suspend fun moveToFolder(ids: List<String>, folderId: Long?) = withContext(Dispatchers.IO) {
        documentDao.setFolder(ids, folderId)
    }

    suspend fun setOcrText(id: String, text: String?) = withContext(Dispatchers.IO) {
        documentDao.setOcrText(id, text, System.currentTimeMillis())
    }

    suspend fun setLastExportFormat(id: String, format: String?) = withContext(Dispatchers.IO) {
        documentDao.setLastExportFormat(id, format)
    }

    suspend fun createFolder(name: String): Long = withContext(Dispatchers.IO) {
        folderDao.insert(FolderEntity(name = name.trim(), createdAt = System.currentTimeMillis()))
    }

    suspend fun renameFolder(id: Long, name: String) = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) folderDao.rename(id, trimmed)
    }

    suspend fun deleteFolder(id: Long) = withContext(Dispatchers.IO) {
        documentDao.clearFolder(id)
        folderDao.delete(id)
    }

    suspend fun totalSize(): Long = withContext(Dispatchers.IO) {
        documentsRoot.listFiles()?.sumOf { directorySize(it) } ?: 0L
    }

    private fun readPageCount(dir: File): Int {
        val metadataFile = File(dir, "scanned_pages/document.json")
        if (metadataFile.exists()) {
            runCatching {
                val root = json.parseToJsonElement(metadataFile.readText())
                root.jsonObject["pages"]?.jsonArray?.size
            }.getOrNull()?.let { return it }
        }
        return File(dir, "scanned_pages").listFiles()
            ?.count { it.extension == "jpg" || it.extension == "png" }
            ?: 0
    }

    private fun firstPageFile(dir: File): File? {
        val processed = File(dir, "scanned_pages")
        val firstId = runCatching {
            val root = json.parseToJsonElement(File(processed, "document.json").readText())
            root.jsonObject["pages"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("id")?.jsonPrimitive?.content
        }.getOrNull()
        val files = processed.listFiles()
            ?.filter { it.extension == "jpg" || it.extension == "png" }
            ?: return null
        return if (firstId != null) {
            files.filter { it.name.startsWith("$firstId.") || it.name.startsWith("$firstId-") }
                .minByOrNull { it.name }
                ?: files.minByOrNull { it.name }
        } else {
            files.minByOrNull { it.name }
        }
    }

    private fun generateCover(id: String) {
        val dir = documentDir(id)
        val source = firstPageFile(dir) ?: return
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= COVER_MAX_SIZE &&
            bounds.outHeight / (sample * 2) >= COVER_MAX_SIZE
        ) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeFile(source.absolutePath, options) ?: return
        try {
            val scale = COVER_MAX_SIZE.toFloat() / maxOf(bitmap.width, bitmap.height)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else bitmap
            File(dir, COVER_NAME).outputStream().use {
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, it)
            }
            if (scaled !== bitmap) scaled.recycle()
        } catch (e: Exception) {
            logger.e("DocumentRepository", "Failed to generate cover for $id", e)
        } finally {
            bitmap.recycle()
        }
    }

    private fun directorySize(dir: File): Long =
        if (!dir.exists()) 0L
        else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    companion object {
        const val COVER_NAME = "cover.jpg"
        private const val COVER_MAX_SIZE = 512
        private const val COPY_SUFFIX = "copie"

        fun defaultName(timestamp: Long): String {
            val format = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm", java.util.Locale.getDefault())
            return "Scan ${format.format(java.util.Date(timestamp))}"
        }
    }
}
