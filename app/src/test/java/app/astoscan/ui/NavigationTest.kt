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

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class NavigationTest {

    @Test
    fun initial_stack() {
        val initial = NavigationState.initial()
        assertThat(initial.current).isEqualTo(Screen.Home)
        assertThat(initial.navigateBack()).isEqualTo(initial)
    }

    @Test
    fun tabs_replace_the_stack() {
        val home = NavigationState.initial()
        val gallery = home.navigateTo(Screen.Gallery)
        assertThat(gallery.stack).containsExactly(Screen.Gallery)
        val settings = gallery.navigateTo(Screen.Settings)
        assertThat(settings.stack).containsExactly(Screen.Settings)
    }

    @Test
    fun push_and_pop() {
        val home = NavigationState.initial()
        val camera = home.navigateTo(Screen.Camera)
        val editor = camera.navigateTo(Screen.Editor(2))
        assertThat(editor.current).isEqualTo(Screen.Editor(2))
        assertThat(editor.navigateBack()).isEqualTo(camera)
        assertThat(editor.navigateBack().navigateBack()).isEqualTo(home)
    }

    @Test
    fun overlays_stack_on_top_of_a_tab() {
        val gallery = NavigationState.initial().navigateTo(Screen.Gallery)
        val about = gallery.navigateTo(Screen.About)
        val licenses = about.navigateTo(Screen.Licenses)
        assertThat(licenses.current).isEqualTo(Screen.Licenses)
        assertThat(licenses.navigateBack()).isEqualTo(about)
        assertThat(licenses.navigateBack().navigateBack()).isEqualTo(gallery)
    }
}
