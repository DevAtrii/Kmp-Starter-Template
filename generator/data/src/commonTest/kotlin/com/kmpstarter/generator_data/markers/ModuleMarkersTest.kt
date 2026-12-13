package com.kmpstarter.generator_data.markers

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModuleMarkersTest {

    private val source = """
        package com.example.app

        import com.kmpstarter.feature_purchases_data.initRevenueCat
        import com.kmpstarter.feature_analytics_data.initMixPanel
        import com.revenuecat.purchases.kmp.LogLevel
        import androidx.compose.runtime.getValue
        import kotlin.time.Duration.Companion.seconds

        fun init() {
            initLogger()
            // starter:module feature-purchases-data begin
            initRevenueCat { logLevel = LogLevel.DEBUG }
            // starter:module feature-purchases-data end
            // starter:module feature-analytics-data begin
            initMixPanel(timeout = 1.seconds)
            // starter:module feature-analytics-data end
        }

        // starter:module feature-analytics-data begin
        private fun extra() {
            // starter:module feature-purchases-data begin
            initRevenueCat { }
            // starter:module feature-purchases-data end
        }
        // starter:module feature-analytics-data end

        private fun initLogger() = Unit
    """.trimIndent()

    @Test
    fun keepsEverythingWhenAllModulesKept() {
        val kept = ModuleMarkers.strip(source, keep = setOf("feature-purchases-data", "feature-analytics-data"))
        assertEquals(source, kept)
    }

    @Test
    fun dropsBlocksAndTheirNowUnusedImports() {
        val kept = ModuleMarkers.strip(source, keep = setOf("feature-analytics-data"))!!
        assertTrue("initRevenueCat" !in kept, kept)
        assertTrue("LogLevel" !in kept, kept)
        assertTrue("import com.kmpstarter.feature_analytics_data.initMixPanel" in kept, kept)
        assertTrue("// starter:module feature-analytics-data begin" in kept, "kept markers stay")
        assertTrue("import androidx.compose.runtime.getValue" in kept, "operator imports are never pruned")
        assertTrue("import kotlin.time.Duration.Companion.seconds" in kept, kept)
    }

    @Test
    fun nestedBlockGoesWithItsParent() {
        val kept = ModuleMarkers.strip(source, keep = setOf("feature-purchases-data"))!!
        assertTrue("private fun extra" !in kept, kept)
        assertTrue("initMixPanel" !in kept, kept)
        assertTrue("seconds" !in kept, "import only used by the dropped block is pruned")
        assertTrue("initRevenueCat { logLevel" in kept, kept)
        assertTrue("\n\n\n" !in kept, "no double blank lines left behind:\n$kept")
    }

    @Test
    fun removedPackagesAreDroppedEvenWhenStillNamed() {
        val content = """
            import com.kmpstarter.feature_purchases_domain.PurchasesLogics
            // starter:module feature-purchases-domain begin
            val x = 1
            // starter:module feature-purchases-domain end
            // PurchasesLogics is mentioned in a comment only
            val y = "PurchasesLogics"
        """.trimIndent()
        val kept = ModuleMarkers.strip(
            content,
            keep = emptySet(),
            removedPackages = setOf(ModuleMarkers.packageOf("feature-purchases-domain")),
        )!!
        assertTrue("import" !in kept, kept)
    }

    @Test
    fun fileMarkerOwnsTheWholeFile() {
        val content = "// starter:module feature-purchases-presentation file\npackage a\n\nval paywall = 1\n"
        assertEquals("feature-purchases-presentation", ModuleMarkers.fileOwner(content))
        assertNull(ModuleMarkers.strip(content, keep = emptySet()))
        assertEquals(content, ModuleMarkers.strip(content, keep = setOf("feature-purchases-presentation")))
    }

    @Test
    fun filesWithoutMarkersAreUntouched() {
        val content = "package a\n\nimport b.C\n\nval x = 1\n"
        assertEquals(content, ModuleMarkers.strip(content, keep = emptySet()))
    }

    @Test
    fun validateReportsUnbalancedAndMalformedMarkers() {
        val bad = """
            // starter:module a begin
            // starter:module b end
            // starter:module c begin
            // starter:module Bad Id
        """.trimIndent()
        val problems = ModuleMarkers.validate(bad)
        assertTrue(problems.any { "closes 'a begin'" in it }, problems.toString())
        assertTrue(problems.any { "'c begin' is never closed" in it }, problems.toString())
        assertTrue(problems.any { "malformed" in it }, problems.toString())
        assertFailsWith<IllegalArgumentException> { ModuleMarkers.strip(bad, keep = emptySet()) }
    }

    @Test
    fun aQualifiedNestedTypeIsNotAUseOfTheImport() {
        val content = """
            package app

            import com.revenuecat.LogLevel
            import com.x.getProvider

            fun init() {
                // starter:module purchases begin
                configure(LogLevel.DEBUG)
                // starter:module purchases end
                Logger.setLevel(Logger.LogLevel.VERBOSE)
                scope.getProvider()
            }
        """.trimIndent()
        val stripped = ModuleMarkers.strip(content, keep = emptySet())!!
        assertFalse("import com.revenuecat.LogLevel" in stripped, stripped)
        assertTrue("import com.x.getProvider" in stripped, "an extension call after a dot is a use")
    }

    @Test
    fun blocksReturnTheCodeOfEachModule() {
        val content = """
            fun init() {
                // starter:module a begin
                startA()
                    // starter:module b begin
                    startB()
                    // starter:module b end
                // starter:module a end
            }
        """.trimIndent()
        assertEquals(
            listOf(
                ModuleMarkers.Block(id = "a", code = "startA()\n    startB()"),
                ModuleMarkers.Block(id = "b", code = "startB()"),
            ),
            ModuleMarkers.blocks(content),
        )
    }

    @Test
    fun packageOfMatchesStarterPackages() {
        assertEquals("com.kmpstarter.feature_remote_config_data", ModuleMarkers.packageOf("feature-remote-config-data"))
        assertEquals("com.kmpstarter.feature_analytics_data_firebase", ModuleMarkers.packageOf("feature-analytics-data-firebase"))
    }
}
