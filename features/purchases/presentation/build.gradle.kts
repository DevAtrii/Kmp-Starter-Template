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
    alias(libs.plugins.kotlin.serialization)
    id(libs.plugins.build.koin.compose.get().pluginId)
    id(libs.plugins.build.compose.multiplatform.get().pluginId)
    id(libs.plugins.build.common.get().pluginId)
}

val packageName = "com.atriidev.feature_purchases_presentation"
val xcfName = "FeaturePurchasesPresentationKit"

compose.resources {
    generateResClass = never
}

kotlin {
    android {
        namespace = packageName
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
    }

    iosArm64()
    iosSimulatorArm64()



    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = xcfName
            freeCompilerArgs += "-Xbinary=bundleId=$packageName"
        }
    }


    sourceSets {
        commonMain.dependencies {
            implementation(projects.starter.ui.layouts)
            api(projects.features.purchases.domain)
        }

        androidMain.dependencies {
        }

        iosMain.dependencies {
        }
    }
}