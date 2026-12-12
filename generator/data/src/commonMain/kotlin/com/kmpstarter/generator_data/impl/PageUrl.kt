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

/**
 * Resolves [url] against the page the app runs in (`document.baseURI`) so a relative URL such as
 * `source/manifest.json` works under a sub-path like `/<repo>/generator/`. Outside a browser it
 * returns [url] unchanged.
 */
internal expect fun resolveAgainstPage(url: String): String
