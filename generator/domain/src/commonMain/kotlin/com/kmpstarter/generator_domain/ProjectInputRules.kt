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

/**
 * Defaults and validation for the values a user types when creating a project.
 * Shared by the CLI, the web generator and the repository so all three agree.
 *
 * Every `validate*` function returns `null` when the value is valid, otherwise a message for the user.
 */
object ProjectInputRules {

    const val MAX_APP_NAME_LENGTH = 50

    private val PACKAGE_REGEX = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
    private val FEATURE_REGEX = Regex("^[A-Za-z][A-Za-z0-9 _-]*$")
    private val APP_NAME_FORBIDDEN = setOf('"', '\\', '$', '/', ':', '*', '?', '<', '>', '|', '`')

    /** Kotlin hard keywords plus Java reserved words: either breaks generated sources or `R` classes. */
    private val RESERVED_WORDS = setOf(
        // Kotlin hard keywords
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if", "in",
        "interface", "is", "null", "object", "package", "return", "super", "this", "throw",
        "true", "try", "typealias", "typeof", "val", "var", "when", "while",
        // Java reserved words
        "abstract", "assert", "boolean", "byte", "case", "catch", "char", "const", "default",
        "double", "enum", "extends", "final", "finally", "float", "goto", "implements", "import",
        "instanceof", "int", "long", "native", "new", "private", "protected", "public", "short",
        "static", "strictfp", "switch", "synchronized", "throws", "transient", "void", "volatile",
    )

    /** Folders that already exist under `features/` in the template. */
    private val RESERVED_FEATURE_NAMES = setOf(
        "analytics", "core", "database", "locale", "navigation", "notifications",
        "purchases", "remote-config", "remoteconfig", "resources", "your-feature",
    )

    fun suggestPackageName(appName: String): String {
        val slug = appName
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "")
            .trimStart { it.isDigit() }
            .ifBlank { "myapp" }
        val segment = if (slug in RESERVED_WORDS) "${slug}app" else slug
        return "com.example.$segment"
    }

    fun suggestFeatureName(appName: String): String {
        val slug = appName
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .trimStart { it.isDigit() || it == '-' }
        return when {
            slug.isBlank() -> "notes"
            validateFeatureName(slug) != null -> "notes"
            else -> slug
        }
    }

    /** Default output file for an app: `Demo App` → `demo-app.zip`. */
    fun zipFileName(appName: String): String =
        appName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "starter-app" } + ".zip"

    fun validateAppName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "App name is required."
            trimmed.length > MAX_APP_NAME_LENGTH -> "Keep the app name under $MAX_APP_NAME_LENGTH characters."
            trimmed.none { it.isLetterOrDigit() } -> "App name needs at least one letter or digit."
            trimmed.any { it in APP_NAME_FORBIDDEN } ->
                "App name can't contain any of: ${APP_NAME_FORBIDDEN.joinToString(" ")}"
            else -> null
        }
    }

    fun validatePackageName(packageName: String): String? {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) return "Package name is required."
        if (!PACKAGE_REGEX.matches(trimmed)) {
            return "Use lowercase segments separated by dots, each starting with a letter, e.g. com.example.myapp."
        }
        val reserved = trimmed.split('.').firstOrNull { it in RESERVED_WORDS }
        if (reserved != null) {
            return "'$reserved' is a reserved word and can't be a package segment."
        }
        return null
    }

    fun validateFeatureName(featureName: String): String? {
        val trimmed = featureName.trim()
        if (trimmed.isEmpty()) return "Feature name is required."
        if (!FEATURE_REGEX.matches(trimmed)) {
            return "Start with a letter and use only letters, digits, spaces, '-' or '_', e.g. notes."
        }
        val tokens = featureTokens(trimmed)
        if (tokens.isEmpty()) return "Feature name is required."
        val includeName = tokens.joinToString("-")
        if (includeName in RESERVED_FEATURE_NAMES || tokens.joinToString("") in RESERVED_FEATURE_NAMES) {
            return "'$includeName' is already a starter module. Pick another name, e.g. ${includeName}-app."
        }
        val reserved = tokens.firstOrNull { it in RESERVED_WORDS }
        if (reserved != null) {
            return "'$reserved' is a reserved word. Pick another feature name."
        }
        return null
    }

    /** Same tokenization as [StarterProject] uses for feature names. */
    private fun featureTokens(featureName: String): List<String> =
        featureName
            .split('_', '-', ' ')
            .map { it.lowercase() }
            .filter { it.isNotBlank() }
}
