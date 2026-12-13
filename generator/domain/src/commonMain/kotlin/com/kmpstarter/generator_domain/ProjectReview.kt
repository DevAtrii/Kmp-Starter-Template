package com.kmpstarter.generator_domain

/** The review summary shown before generating, shared by the CLI and the web generator. */
object ProjectReview {

    fun rows(project: StarterProject, output: String): List<Pair<String, String>> {
        val optionalCount = project.modules.count { module -> ModuleCatalog.optionFor(module)?.required == false }
        return listOf(
            "App name" to project.projectName,
            "Package" to project.packageName,
            "Mode" to project.mode.label,
            "Feature" to project.featureName.orEmpty(),
            "Modules" to "${project.modules.size} ($optionalCount optional)",
            "Workflows" to if (project.includeWorkflows) "yes" else "no",
            "Output" to output,
        )
    }
}
