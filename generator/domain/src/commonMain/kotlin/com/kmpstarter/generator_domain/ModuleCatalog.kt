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

/** Groups used to present modules (CLI picker titles, web module cards). */
enum class ModuleGroup(val label: String) {
    FOUNDATION("Foundation"),
    CORE("Core"),
    DATABASE("Database"),
    ANALYTICS("Analytics"),
    NOTIFICATIONS("Notifications"),
    PURCHASES("Purchases"),
    REMOTE_CONFIG("Remote Config"),
}

data class ModuleOption(
    val module: StarterModules,
    /** Published artifact id, also the id users type for `--modules` / `--module`. */
    val id: String,
    val label: String,
    val description: String,
    val group: ModuleGroup,
    val required: Boolean = false,
) {
    /** Unique, human readable title, e.g. `Analytics · Data (feature-analytics-data)`. */
    val title: String get() = "${group.label} · $label ($id)"
}

data class ModuleResolution(
    /** Every module to add, dependencies first. */
    val modules: List<StarterModules>,
    /**
     * Modules that were neither required nor selected, but are needed by another module,
     * mapped to the module that first needed them.
     */
    val autoAdded: Map<StarterModules, StarterModules>,
)

/**
 * Single source of truth for the modules a user can pick, shared by the CLI and the web generator.
 */
object ModuleCatalog {

    val options: List<ModuleOption> = listOf(
        // Foundation (starter libraries)
        option(
            module = StarterModules.Starter.Core,
            label = "Starter Core",
            description = "Core of the starter template: platform info, datastores (theme, onboarding) and app-wide events like snackbars.",
            group = ModuleGroup.FOUNDATION,
            required = true,
        ),
        option(
            module = StarterModules.Starter.Utils,
            label = "Starter Utils",
            description = "Plain Kotlin utilities shared by every module.",
            group = ModuleGroup.FOUNDATION,
            required = true,
        ),
        option(
            module = StarterModules.Starter.Native.Bindings,
            label = "Native Bindings",
            description = "iOS bindings for platform APIs that Kotlin cannot call directly.",
            group = ModuleGroup.FOUNDATION,
            required = true,
        ),
        option(
            module = StarterModules.Starter.Ui.Utils,
            label = "UI Utils",
            description = "Compose UI utilities: MVI view model base, keyboard and focus helpers, in-app updates and reviews, file manager.",
            group = ModuleGroup.FOUNDATION,
            required = true,
        ),
        option(
            module = StarterModules.Starter.Ui.Components,
            label = "UI Components",
            description = "Reusable Material 3 UI components.",
            group = ModuleGroup.FOUNDATION,
            required = true,
        ),
        option(
            module = StarterModules.Starter.Ui.Layouts,
            label = "UI Layouts",
            description = "Reusable layouts built on the components: loading and empty states.",
            group = ModuleGroup.FOUNDATION,
            required = true,
        ),

        // Core app stack
        option(
            module = StarterModules.Features.Core.Data,
            label = "Core Data",
            description = "Shared data layer: repositories that every feature can use (e.g. onboarding).",
            group = ModuleGroup.CORE,
            required = true,
        ),
        option(
            module = StarterModules.Features.Core.Domain,
            label = "Core Domain",
            description = "Shared domain models and use cases every feature can depend on.",
            group = ModuleGroup.CORE,
            required = true,
        ),
        option(
            module = StarterModules.Features.Core.Presentation,
            label = "Core Presentation",
            description = "Shared presentation layer: splash and onboarding screens with their view models.",
            group = ModuleGroup.CORE,
            required = true,
        ),
        option(
            module = StarterModules.Features.Resources,
            label = "Resources",
            description = "Strings, images and other Compose resources, plus localization helpers.",
            group = ModuleGroup.CORE,
            required = true,
        ),
        option(
            module = StarterModules.Features.Navigation,
            label = "Navigation",
            description = "Navigation 3 setup: navigator, back stack and screen definitions.",
            group = ModuleGroup.CORE,
            required = true,
        ),
        option(
            module = StarterModules.Features.Locale,
            label = "Locale",
            description = "In-app language switching with a ready-made locale selector.",
            group = ModuleGroup.CORE,
            required = true,
        ),

        // Database
        option(
            module = StarterModules.Features.Database,
            label = "Database",
            description = "Room database setup with entities, DAOs and migrations.",
            group = ModuleGroup.DATABASE,
        ),

        // Analytics
        option(
            module = StarterModules.Features.Analytics.Domain,
            label = "Domain",
            description = "Analytics interface and events that the rest of the app logs against.",
            group = ModuleGroup.ANALYTICS,
            required = true,
        ),
        option(
            module = StarterModules.Features.Analytics.Data,
            label = "Data",
            description = "Analytics implementation with Mixpanel and multi-provider event routing.",
            group = ModuleGroup.ANALYTICS,
        ),
        option(
            module = StarterModules.Features.Analytics.DataFirebase,
            label = "Firebase",
            description = "Firebase Analytics provider for the analytics module.",
            group = ModuleGroup.ANALYTICS,
        ),

        // Notifications
        option(
            module = StarterModules.Features.Notifications.Core,
            label = "Core",
            description = "Notification channels and shared setup (Alarmee).",
            group = ModuleGroup.NOTIFICATIONS,
        ),
        option(
            module = StarterModules.Features.Notifications.Local,
            label = "Local",
            description = "Schedule local notifications and reminders on Android and iOS.",
            group = ModuleGroup.NOTIFICATIONS,
        ),
        option(
            module = StarterModules.Features.Notifications.Push,
            label = "Push",
            description = "Push notifications (Alarmee push).",
            group = ModuleGroup.NOTIFICATIONS,
        ),

        // Purchases
        option(
            module = StarterModules.Features.Purchases.Domain,
            label = "Domain",
            description = "Purchase and subscription models and use cases.",
            group = ModuleGroup.PURCHASES,
        ),
        option(
            module = StarterModules.Features.Purchases.Data,
            label = "Data",
            description = "In-app purchases and subscriptions with RevenueCat.",
            group = ModuleGroup.PURCHASES,
        ),
        option(
            module = StarterModules.Features.Purchases.Presentation,
            label = "Presentation",
            description = "Ready-made paywall screens, discount dialog and purchases view model.",
            group = ModuleGroup.PURCHASES,
        ),

        // Remote Config
        option(
            module = StarterModules.Features.RemoteConfig.Domain,
            label = "Domain",
            description = "Remote config keys and use cases.",
            group = ModuleGroup.REMOTE_CONFIG,
        ),
        option(
            module = StarterModules.Features.RemoteConfig.Data,
            label = "Data",
            description = "Firebase Remote Config implementation.",
            group = ModuleGroup.REMOTE_CONFIG,
        ),
        option(
            module = StarterModules.Features.RemoteConfig.Presentation,
            label = "Presentation",
            description = "Compose helpers to read remote config values in UI.",
            group = ModuleGroup.REMOTE_CONFIG,
        ),
    )

    fun requiredModules(): List<StarterModules> =
        options.filter { it.required }.map { it.module }

    fun optionalOptions(): List<ModuleOption> =
        options.filter { !it.required }

    fun findById(id: String): ModuleOption? =
        options.find { it.id.equals(id.trim(), ignoreCase = true) }

    fun optionFor(module: StarterModules): ModuleOption? =
        options.find { it.module == module }

    fun labelFor(module: StarterModules): String =
        optionFor(module)?.let { "${it.group.label} ${it.label}" }
            ?: module::class.simpleName.orEmpty()

    /** Resolves `all` or a comma-separated list of module ids. Required modules are always included. */
    fun resolveModules(raw: String): List<StarterModules> {
        if (raw.trim().equals("all", ignoreCase = true)) {
            return ensureRequiredIncluded(options.map { it.module })
        }

        val selectedIds = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val resolved = selectedIds.map { id ->
            findById(id)?.module
                ?: throw IllegalArgumentException(
                    "Unknown module '$id'. Use one of: ${options.joinToString { it.id }}",
                )
        }

        return ensureRequiredIncluded(resolved)
    }

    fun ensureRequiredIncluded(selected: Collection<StarterModules>): List<StarterModules> =
        resolveWithReasons(selected).modules

    /**
     * Adds required modules and every transitive dependency of [selected], dependencies first.
     * Reports which modules were pulled in only because another module needs them.
     */
    fun resolveWithReasons(selected: Collection<StarterModules>): ModuleResolution {
        val explicit = (requiredModules() + selected).toSet()
        val ordered = linkedSetOf<StarterModules>()
        val autoAdded = linkedMapOf<StarterModules, StarterModules>()

        fun visit(current: StarterModules) {
            if (current in ordered) return
            current.dependencies().forEach { dependency ->
                if (dependency !in explicit && dependency !in autoAdded) {
                    autoAdded[dependency] = current
                }
                visit(dependency)
            }
            ordered.add(current)
        }

        (requiredModules() + selected).forEach(::visit)
        return ModuleResolution(modules = ordered.toList(), autoAdded = autoAdded)
    }

    private fun option(
        module: StarterModules,
        label: String,
        description: String,
        group: ModuleGroup,
        required: Boolean = false,
    ): ModuleOption = ModuleOption(
        module = module,
        id = module.mavenArtifactId(),
        label = label,
        description = description,
        group = group,
        required = required,
    )
}
