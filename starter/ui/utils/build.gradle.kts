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
    id(libs.plugins.build.compose.multiplatform.get().pluginId)
    id(libs.plugins.build.koin.compose.get().pluginId)
    id(libs.plugins.build.common.get().pluginId)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "com.kmpstarter.ui_utils"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
        this.compilerOptions {
            jvmTarget.set(CommonPlugin.JVM_VERSION)
        }
    }


    val xcfName = "starter:ui:utilsKit"


    iosArm64 {
        binaries.framework {
            baseName = xcfName
        }
    }

    iosSimulatorArm64 {
        binaries.framework {
            baseName = xcfName
        }
    }


    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlin.stdlib)
                // Add KMP dependencies here
                api(projects.starter.core)
                implementation(libs.kotlinx.datetime)
                // kotlin
                implementation(libs.kotlinx.serialization.json)
                api(libs.ui.backhandler)
            }
        }


        androidMain {
            dependencies {
                // google play services
                implementation(libs.play.app.review.ktx)
                implementation(libs.play.app.update.ktx)
                implementation(libs.kotlinx.coroutines.play.services)
                implementation(libs.androidx.browser)
            }
        }


        iosMain {
            dependencies {

            }
        }
    }

}