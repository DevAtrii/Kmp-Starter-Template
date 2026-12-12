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

import com.kmpstarter.generator_data.StarterProjectsRepositoryImpl
import com.kmpstarter.generator_data.impl.BundledSourceCodeProvider
import com.kmpstarter.generator_data.impl.GithubSourceCodeProvider
import com.kmpstarter.generator_data.impl.InMemoryFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider
import com.kmpstarter.generator_domain.StarterProjectsRepository
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Koin module for the browser generator. Same graph as [generatorDiModule], except:
 * - files live in one shared [InMemoryFileManager];
 * - starter source comes from [BundledSourceCodeProvider], which reads `<sourceBaseUrl>manifest.json`
 *   and the zip it names from the app's own origin, since GitHub's zipball has no CORS.
 *
 * @param sourceBaseUrl folder that holds `manifest.json`, relative to the page or absolute.
 */
fun generatorWebDiModule(
    sourceBaseUrl: String = BundledSourceCodeProvider.DEFAULT_BASE_URL,
): Module = module {
    single { GithubSourceCodeProvider.defaultHttpClient() }
    single { InMemoryFileManager() } bind StarterProjectFileManager::class
    factoryOf(::StarterProjectsRepositoryImpl) bind StarterProjectsRepository::class
    single {
        BundledSourceCodeProvider(
            baseUrl = sourceBaseUrl,
            httpClient = get(),
            fileManager = get(),
        )
    } bind StarterProjectSourceCodeProvider::class
}
