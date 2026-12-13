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

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModuleCatalogTest {

    @Test
    fun allSelectsEveryCatalogModule() {
        val resolved = ModuleCatalog.resolveModules("all")
        assertEquals(ModuleCatalog.options.map { it.module }.toSet(), resolved.toSet())
    }

    @Test
    fun unknownModuleFailsFast() {
        val error = assertFails {
            ModuleCatalog.resolveModules("not-a-module")
        }
        assertContains(error.message ?: "", "Unknown module")
    }

    @Test
    fun selectingOptionalModuleStillKeepsRequiredOnes() {
        val resolved = ModuleCatalog.resolveModules("feature-database")
        val ids = resolved.map { it.mavenArtifactId() }.toSet()

        assertTrue("starter-core" in ids)
        assertTrue("feature-database" in ids)
        assertTrue("feature-resources" in ids)
        assertEquals(StarterModules.Features.Database, ModuleCatalog.findById("feature-database")?.module)
    }

    @Test
    fun selectingAnalyticsDataAlsoIncludesAnalyticsDomain() {
        val resolved = ModuleCatalog.resolveModules("feature-analytics-data")
        val ids = resolved.map { it.mavenArtifactId() }.toSet()

        assertTrue("feature-analytics-data" in ids)
        assertTrue("feature-analytics-domain" in ids)
        assertTrue("starter-core" in ids)
    }

    @Test
    fun layoutsIdMatchesPublishedArtifact() {
        val option = ModuleCatalog.optionFor(StarterModules.Starter.Ui.Layouts)!!
        assertEquals("starter-ui-layouts", option.id)
        assertEquals("UI Layouts", option.label)
        assertTrue(option.required)
    }

    @Test
    fun everyStarterModuleIsInTheCatalogOnce() {
        val catalogModules = ModuleCatalog.options.map { it.module }
        assertEquals(catalogModules.size, catalogModules.toSet().size)
        assertEquals(StarterModules.all().toSet(), catalogModules.toSet())
    }

    @Test
    fun titlesAndIdsAreUniqueAndDescribed() {
        val options = ModuleCatalog.options
        assertEquals(options.size, options.map { it.title }.toSet().size)
        assertEquals(options.size, options.map { it.id }.toSet().size)
        options.forEach { assertTrue(it.description.isNotBlank(), "Missing description for ${it.id}") }
    }

    @Test
    fun requiredModulesMatchDomainRequiredList() {
        assertEquals(StarterModules.required().toSet(), ModuleCatalog.requiredModules().toSet())
    }

    @Test
    fun dependenciesComeBeforeDependents() {
        val resolved = ModuleCatalog.resolveModules("all")
        resolved.forEachIndexed { index, module ->
            module.dependencies().forEach { dependency ->
                assertTrue(
                    resolved.indexOf(dependency) < index,
                    "${dependency.mavenArtifactId()} must come before ${module.mavenArtifactId()}",
                )
            }
        }
    }

    @Test
    fun autoAddedModulesReportWhoNeedsThem() {
        val resolution = ModuleCatalog.resolveWithReasons(
            listOf(StarterModules.Features.Notifications.Push),
        )

        assertTrue(StarterModules.Features.Notifications.Push in resolution.modules)
        assertTrue(StarterModules.Features.Notifications.Core in resolution.modules)
        assertEquals(
            StarterModules.Features.Notifications.Push,
            resolution.autoAdded[StarterModules.Features.Notifications.Core],
        )
    }

    @Test
    fun explicitlySelectedOrRequiredModulesAreNotReportedAsAutoAdded() {
        val resolution = ModuleCatalog.resolveWithReasons(
            listOf(
                StarterModules.Features.Notifications.Core,
                StarterModules.Features.Notifications.Local,
            ),
        )

        assertFalse(StarterModules.Features.Notifications.Core in resolution.autoAdded)
        ModuleCatalog.requiredModules().forEach { required ->
            assertFalse(required in resolution.autoAdded, "${required.mavenArtifactId()} is required")
        }
    }
}
