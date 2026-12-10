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
package app.astoscan.ui

import android.content.Context
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import app.astoscan.domain.Jpeg
import app.astoscan.domain.PageViewKey
import app.astoscan.domain.Rotation
import app.astoscan.ui.state.DocumentUiModel
import app.astoscan.ui.state.PageThumbnail
import app.astoscan.imageprocessing.ColorMode

fun dummyNavigation(): Navigation {
    return Navigation(
        toHome = {}, toGallery = {}, toSettings = {}, toCameraScreen = {}, toEditorScreen = {},
        toCropScreen = {}, toExportScreen = {}, toOcrScreen = {}, toAboutScreen = {},
        toLibrariesScreen = {}, toOcrLanguagesScreen = {}, back = {}, shouldDisplayBackButton = { true },
    )
}

fun fakeDocument(pageIds: ImmutableList<String>, context: Context): DocumentUiModel {
    val pageKeys = pageIds.map {
        PageThumbnail(PageViewKey(it, Rotation.R0, ColorMode.COLOR, 0), fakeImage(it, context))
    }.toImmutableList()
    return DocumentUiModel(pageKeys)
}

fun fakeImage(id: String, context: Context): Jpeg =
    Jpeg(context.assets.open("${id}.jpg").readBytes())
