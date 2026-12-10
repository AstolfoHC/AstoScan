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
package app.astoscan.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.astoscan.R

enum class AppTab { HOME, GALLERY, SETTINGS }

@Composable
fun AstoScanBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    NavigationBar {
        AppTab.entries.forEach { tab ->
            val isSelected = tab == selected
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = when (tab) {
                            AppTab.HOME -> if (isSelected) Icons.Filled.Home else Icons.Outlined.Home
                            AppTab.GALLERY -> if (isSelected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
                            AppTab.SETTINGS -> if (isSelected) Icons.Filled.Settings else Icons.Outlined.Settings
                        },
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        stringResource(
                            when (tab) {
                                AppTab.HOME -> R.string.nav_home
                                AppTab.GALLERY -> R.string.nav_gallery
                                AppTab.SETTINGS -> R.string.nav_settings
                            }
                        )
                    )
                },
            )
        }
    }
}
