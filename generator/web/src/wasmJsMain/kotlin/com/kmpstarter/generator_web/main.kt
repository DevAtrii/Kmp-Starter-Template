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
import com.kmpstarter.generator_domain.StarterProjectsRepository
import com.kmpstarter.generator_web.presentation.DemoStarterProjectsRepository
import com.kmpstarter.generator_web.presentation.GeneratorViewModel
import com.kmpstarter.generator_web.ui.GeneratorApp
import kotlinx.browser.document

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

private fun createRepository(demo: Boolean): StarterProjectsRepository =
    // The in-browser repository (bundled source + in-memory files) is wired in once the web data layer lands.
    DemoStarterProjectsRepository()
