package com.kmpstarter.generator_domain

/** How the CLI and the web generator name a [ProjectMode]. */
val ProjectMode.label: String
    get() = when (this) {
        ProjectMode.LIB -> "Library"
        ProjectMode.MODULE -> "Module"
    }

/** One-line explanation of a [ProjectMode], shown next to the choice. */
val ProjectMode.description: String
    get() = when (this) {
        ProjectMode.LIB -> "Starter modules come from Maven Central as libraries. Small project, easy upgrades."
        ProjectMode.MODULE -> "Starter modules are copied in as Gradle modules, so you can edit their source."
    }
