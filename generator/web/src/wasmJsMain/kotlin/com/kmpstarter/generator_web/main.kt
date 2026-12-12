/*
 *
 *  *
 *  *  * Copyright (c) 2026
 *  *  *
 *  *  * Author: Athar Gul
 *  *  * GitHub: https://github.com/DevAtrii/Kmp-Starter-Template
 *  *  * YouTube: https://www.youtube.com/@devatrii/videos
 *  *  *
 *  *  * All rights reserved.
 *  *
 *  *
 *
 */

package com.kmpstarter.generator_web

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.kmpstarter.generator_data.di.generatorWebDiModule
import com.kmpstarter.generator_domain.StarterProjectsRepository
import com.kmpstarter.generator_web.presentation.DemoStarterProjectsRepository
import com.kmpstarter.generator_web.presentation.GeneratorViewModel
import com.kmpstarter.generator_web.ui.GeneratorApp
import kotlinx.browser.document
import org.koin.dsl.koinApplication

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val platform = BrowserPlatform()
    val repository = createRepository(demo = isDemoMode())
    removeSplash()
    ComposeViewport(document.body!!) {
        val scope = rememberCoroutineScope()
        val viewModel = remember { GeneratorViewModel(repository = repository, scope = scope) }
        GeneratorApp(viewModel = viewModel, platform = platform)
    }
}

/**
 * The real generator runs fully in the browser: starter source from `source/manifest.json` next to
 * the page, files in memory. `?demo` swaps in a repository that only walks the steps, for UI work
 * without a bundled source zip.
 */
private fun createRepository(demo: Boolean): StarterProjectsRepository {
    if (demo) return DemoStarterProjectsRepository()
    return koinApplication { modules(generatorWebDiModule()) }.koin.get()
}
