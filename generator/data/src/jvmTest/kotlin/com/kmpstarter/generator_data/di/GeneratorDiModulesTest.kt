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

package com.kmpstarter.generator_data.di

import com.kmpstarter.generator_data.impl.BundledSourceCodeProvider
import com.kmpstarter.generator_data.impl.GithubSourceCodeProvider
import com.kmpstarter.generator_data.impl.InMemoryFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider
import com.kmpstarter.generator_domain.StarterProjectsRepository
import io.ktor.client.HttpClient
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertSame

class GeneratorDiModulesTest {

    @Test
    fun cliModuleSharesOneFileManager() = withKoin(koinApplication { modules(generatorDiModule) }.koin) { koin ->
        assertSame(koin.get<StarterProjectFileManager>(), koin.get<StarterProjectFileManager>())
        assertIs<GithubSourceCodeProvider>(koin.get<StarterProjectSourceCodeProvider>())
        koin.get<StarterProjectsRepository>()
    }

    @Test
    fun webModuleUsesInMemoryFilesAndBundledSource() =
        withKoin(koinApplication { modules(generatorWebDiModule("https://example.test/generator/source/")) }.koin) { koin ->
            val fileManager = koin.get<StarterProjectFileManager>()
            assertIs<InMemoryFileManager>(fileManager)
            assertSame(fileManager, koin.get<StarterProjectFileManager>())
            assertIs<BundledSourceCodeProvider>(koin.get<StarterProjectSourceCodeProvider>())
            koin.get<StarterProjectsRepository>()
        }

    private fun withKoin(koin: Koin, block: (Koin) -> Unit) {
        try {
            block(koin)
        } finally {
            koin.getOrNull<HttpClient>()?.close()
            koin.close()
        }
    }
}
