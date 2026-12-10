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
package app.astoscan

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import app.astoscan.data.ScanSession
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import java.io.File
import java.util.UUID

class SessionViewModel(
    app: Application,
    val launchMode: LaunchMode,
    appContainer: AppContainer,
) : AndroidViewModel(app) {

    private val sessionDir: File = when (launchMode) {
        LaunchMode.NORMAL -> File(app.filesDir, "session")
        LaunchMode.EXTERNAL_SCAN_TO_PDF ->
            File(appContainer.sessionsRoot(), UUID.randomUUID().toString()).apply { mkdirs() }
    }

    val scanSession = ScanSession(
        context = app,
        documents = appContainer.documentRepository,
        logger = appContainer.logger,
        scratchDir = sessionDir,
    )

    override fun onCleared() {
        if (launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF) {
            sessionDir.deleteRecursively()
        }
    }
}

class SessionViewModelFactory(
    private val application: Application,
    private val launchMode: LaunchMode,
    private val appContainer: AppContainer,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(
        modelClass: Class<T>,
        extras: CreationExtras,
    ): T {
        return SessionViewModel(application, launchMode, appContainer) as T
    }
}
