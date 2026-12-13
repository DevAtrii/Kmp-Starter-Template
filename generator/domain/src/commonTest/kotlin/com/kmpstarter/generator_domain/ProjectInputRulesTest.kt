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
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ProjectInputRulesTest {

    @Test
    fun suggestedValuesAreAlwaysValid() {
        listOf("My App", "Notes 2", "123 Go!", "", "class", "Ünïcødé", "remote config").forEach { name ->
            val pkg = ProjectInputRules.suggestPackageName(name)
            val feature = ProjectInputRules.suggestFeatureName(name)
            assertNull(ProjectInputRules.validatePackageName(pkg), "package '$pkg' from '$name'")
            assertNull(ProjectInputRules.validateFeatureName(feature), "feature '$feature' from '$name'")
        }
    }

    @Test
    fun suggestions() {
        assertEquals("com.example.myapp", ProjectInputRules.suggestPackageName("My App"))
        assertEquals("my-app", ProjectInputRules.suggestFeatureName("My App"))
        assertEquals("notes", ProjectInputRules.suggestFeatureName("   "))
    }

    @Test
    fun validPackageNames() {
        listOf("com.example.app", "io.github.dev_atrii", "dev.atherio.starter2").forEach {
            assertNull(ProjectInputRules.validatePackageName(it), it)
        }
    }

    @Test
    fun invalidPackageNames() {
        listOf(
            "",
            "app",
            "com.Example.app",
            "com.example.",
            "com..example",
            "com.1example",
            "com.example.class",
            "com.example.new",
            "com example",
        ).forEach {
            assertNotNull(ProjectInputRules.validatePackageName(it), "'$it' should be invalid")
        }
    }

    @Test
    fun featureNamesThatCollideWithStarterModulesAreRejected() {
        listOf("core", "analytics", "database", "remote-config", "Remote Config", "your-feature").forEach {
            assertNotNull(ProjectInputRules.validateFeatureName(it), "'$it' should be rejected")
        }
    }

    @Test
    fun featureNameRules() {
        listOf("notes", "my-notes", "My Notes", "todo_list2").forEach {
            assertNull(ProjectInputRules.validateFeatureName(it), it)
        }
        listOf("", "2notes", "notes!", "class", "-notes").forEach {
            assertNotNull(ProjectInputRules.validateFeatureName(it), "'$it' should be invalid")
        }
    }

    @Test
    fun appNameRules() {
        assertNull(ProjectInputRules.validateAppName("My App"))
        assertNotNull(ProjectInputRules.validateAppName(""))
        assertNotNull(ProjectInputRules.validateAppName("   "))
        assertNotNull(ProjectInputRules.validateAppName("My \"App\""))
        assertNotNull(ProjectInputRules.validateAppName("a".repeat(ProjectInputRules.MAX_APP_NAME_LENGTH + 1)))
    }
}
