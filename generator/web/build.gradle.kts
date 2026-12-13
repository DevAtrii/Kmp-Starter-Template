import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl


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

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    // from build logic
    alias(libs.plugins.kotlin.serialization)
    id(libs.plugins.build.koin.compose.get().pluginId)
    id(libs.plugins.build.common.get().pluginId)
    id(libs.plugins.build.compose.multiplatform.get().pluginId)
}

compose.resources {
    generateResClass = auto
    packageOfResClass = "com.kmpstarter.generator_web.resources"
    publicResClass = false
}

/** Where [bundleLocalSource] writes source/manifest.json and the source zip for the dev server. */
val localSourceDir = layout.buildDirectory.dir("localSource")

/**
 * Bundles the committed template (git archive HEAD) the way the docs workflow bundles a release,
 * so `wasmJsBrowserDevelopmentRun` can generate real projects. Run it again after committing
 * template changes.
 */
val bundleLocalSource by tasks.registering(Exec::class) {
    group = "web generator"
    description = "Bundles git HEAD as source/manifest.json + zip for the local dev server."
    val outDir = localSourceDir.get().asFile.absolutePath
    workingDir = rootDir
    commandLine(
        "bash", "-c",
        """
        set -euo pipefail
        tmp="${'$'}(mktemp -d)"; trap 'rm -rf "${'$'}tmp"' EXIT
        provider=generator/data/src/commonMain/kotlin/com/kmpstarter/generator_data/interfaces/StarterProjectSourceCodeProvider.kt
        sed -n 's/.*const val MAX_VERSION *= *"\([^"]*\)".*/\1/p' "${'$'}provider" | head -n 1 > "${'$'}tmp/tags"
        git archive --format=zip --prefix=starter/ HEAD -o "${'$'}tmp/source.zip"
        rm -rf "$outDir/source"
        SOURCE_ZIP="${'$'}tmp/source.zip" TAGS_FILE="${'$'}tmp/tags" bash .github/scripts/bundle-generator-source.sh local "$outDir"
        """.trimIndent(),
    )
}

kotlin {
    // adding this so that we don't get error because of build-logic plugins are applied
    android {
        namespace = "com.kmpstarter.generator_web"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
    }
    jvm()
    js {
        browser()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        // Bundle is served from https://starter.atherio.dev/generator/ as generator.js
        outputModuleName.set("generator")
        browser {
            commonWebpackConfig {
                outputFileName = "generator.js"
                // Dev server also serves build/localSource (see bundleLocalSource), so the real
                // generator finds source/manifest.json locally. Production never includes it.
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                    static = (static ?: mutableListOf()).apply { add(localSourceDir.get().asFile.absolutePath) }
                }
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlin.stdlib)
            api(projects.generator.domain)
            implementation(projects.generator.data)
            implementation(libs.kotlinx.coroutines.core)
        }

        jvmTest.dependencies {
            implementation(libs.kotlin.test)
        }

        jsMain.dependencies {
            implementation(libs.wrappers.browser)
        }

    }

}