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

package com.kmpstarter.generator_data.impl

internal actual fun resolveAgainstPage(url: String): String = resolveWithDocumentBase(url)

@OptIn(ExperimentalWasmJsInterop::class)
private fun resolveWithDocumentBase(url: String): String =
    js("(typeof document !== 'undefined' && document.baseURI) ? new URL(url, document.baseURI).href : url")
