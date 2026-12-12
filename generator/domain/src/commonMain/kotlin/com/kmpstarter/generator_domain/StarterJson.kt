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

package com.kmpstarter.generator_domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class StarterJson(
    val packageName: String,
    val starterVersion: String,
    val mode: ProjectMode,
    /** The app module starter modules are added to (`composeApp`, `shared`, …). Missing in older files. */
    val targetModule: String? = null,
)

/**
 * Reads and writes `starter.json`. Unknown keys are ignored, so a file written by a newer
 * generator still loads, and defaults are left out, so older generators can read new files.
 */
object StarterJsonFormat {
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(text: String): StarterJson = json.decodeFromString(StarterJson.serializer(), text)

    fun encode(starterJson: StarterJson): String = json.encodeToString(StarterJson.serializer(), starterJson)
}
