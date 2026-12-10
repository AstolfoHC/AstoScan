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
 */
package app.astoscan.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.astoscan.data.db.AstoScanDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var database: AstoScanDatabase
    private lateinit var repository: DocumentRepository
    private val logger = Logger { _, _, _ -> }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AstoScanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DocumentRepository(database, folder.newFolder("files"), logger)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun createSession(pageCount: Int = 2): File {
        val dir = folder.newFolder("session")
        val processed = File(dir, "scanned_pages").apply { mkdirs() }
        File(dir, "sources").mkdirs()
        val ids = (1..pageCount).map { "page$it" }
        ids.forEachIndexed { index, id ->
            val bitmap = Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(if (index % 2 == 0) Color.WHITE else Color.LTGRAY)
            File(processed, "$id.jpg").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            bitmap.recycle()
        }
        val pages = ids.joinToString(",") { """{"id":"$it"}""" }
        File(processed, "document.json")
            .writeText("""{"version":2,"pages":[$pages]}""")
        return dir
    }

    @Test
    fun import_session_creates_a_gallery_document() = runTest {
        val document = repository.importSession(createSession(pageCount = 2), "My scan")

        assertThat(document.name).isEqualTo("My scan")
        assertThat(document.pageCount).isEqualTo(2)
        assertThat(document.sizeBytes).isGreaterThan(0L)

        val documents = repository.documents.first()
        assertThat(documents).hasSize(1)
        assertThat(documents.first().name).isEqualTo("My scan")
        assertThat(documents.first().coverFile).exists()
    }

    @Test
    fun rename_favorite_and_delete() = runTest {
        val document = repository.importSession(createSession(), "Draft")

        repository.rename(document.id, "Invoice")
        repository.setFavorite(listOf(document.id), true)
        var stored = repository.get(document.id)
        assertThat(stored?.name).isEqualTo("Invoice")
        assertThat(stored?.isFavorite).isTrue()

        repository.delete(document.id)
        stored = repository.get(document.id)
        assertThat(stored).isNull()
        assertThat(repository.documents.first()).isEmpty()
        assertThat(repository.documentDir(document.id)).doesNotExist()
    }

    @Test
    fun folders_organize_documents() = runTest {
        val document = repository.importSession(createSession(), "Receipts")
        val folderId = repository.createFolder("Taxes")

        repository.moveToFolder(listOf(document.id), folderId)
        val inFolder = repository.documents.first().first()
        assertThat(inFolder.folderId).isEqualTo(folderId)
        assertThat(inFolder.folderName).isEqualTo("Taxes")
        assertThat(repository.folders.first().map { it.name }).containsExactly("Taxes")

        repository.deleteFolder(folderId)
        val afterDelete = repository.documents.first().first()
        assertThat(afterDelete.folderId).isNull()
        assertThat(repository.folders.first()).isEmpty()
    }

    @Test
    fun duplicate_copies_files_and_metadata() = runTest {
        val document = repository.importSession(createSession(pageCount = 1), "Original")
        val copy = repository.duplicate(document.id)

        assertThat(copy).isNotNull()
        assertThat(copy!!.id).isNotEqualTo(document.id)
        assertThat(copy.name).contains("Original")
        assertThat(copy.pageCount).isEqualTo(1)
        assertThat(repository.documents.first()).hasSize(2)
        assertThat(repository.documentDir(copy.id)).exists()

        repository.deleteMany(listOf(document.id, copy.id))
        assertThat(repository.documents.first()).isEmpty()
    }

    @Test
    fun ocr_text_is_stored_and_updated() = runTest {
        val document = repository.importSession(createSession(), "Text")
        repository.setOcrText(document.id, "hello world")
        assertThat(repository.get(document.id)?.ocrText).isEqualTo("hello world")
        repository.setOcrText(document.id, null)
        assertThat(repository.get(document.id)?.ocrText).isNull()
    }
}
