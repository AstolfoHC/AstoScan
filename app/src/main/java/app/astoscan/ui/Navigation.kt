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
package app.astoscan.ui

sealed class Screen {
    data object Home : Screen()
    data object Gallery : Screen()
    data object Settings : Screen()

    data object Camera : Screen()
    data class Editor(val initialPage: Int = 0) : Screen()
    data object Crop : Screen()
    data object Export : Screen()
    data object Ocr : Screen()

    data object About : Screen()
    data object Licenses : Screen()
    data object OcrLanguages : Screen()

    val isTab: Boolean
        get() = this is Home || this is Gallery || this is Settings
}

data class Navigation(
    val toHome: () -> Unit,
    val toGallery: () -> Unit,
    val toSettings: () -> Unit,
    val toCameraScreen: () -> Unit,
    val toEditorScreen: () -> Unit,
    val toCropScreen: () -> Unit,
    val toExportScreen: () -> Unit,
    val toOcrScreen: () -> Unit,
    val toAboutScreen: () -> Unit,
    val toLibrariesScreen: () -> Unit,
    val toOcrLanguagesScreen: () -> Unit,
    val back: () -> Unit,
    val shouldDisplayBackButton: () -> Boolean,
)

data class NavigationState(val stack: List<Screen>) {

    companion object {
        fun initial(): NavigationState = NavigationState(listOf(Screen.Home))
    }

    val current: Screen get() = stack.last()

    fun navigateTo(destination: Screen): NavigationState =
        if (destination.isTab) {
            copy(stack = listOf(destination))
        } else {
            copy(stack = stack + destination)
        }

    fun navigateBack(): NavigationState =
        if (stack.size > 1) copy(stack = stack.dropLast(1)) else this
}
