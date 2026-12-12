# KMP Starter Template: maintainer notes

These notes are for working on the template repository itself. The generator strips this file from
generated projects.

## Adding or renaming a starter module

When you add, rename or remove a module under `starter/` or `features/`, follow
[generator/ADDING_A_MODULE.md](generator/ADDING_A_MODULE.md) in the same change. The `starter` CLI and
the web generator only offer modules registered in `generator/domain` (`StarterModules`,
`ModuleCatalog`), and the web generator needs an icon for each one. The checklist also covers template
markers, publishing, docs and the release order.

Before you finish, run:

```bash
./gradlew :generator:domain:jvmTest :generator:data:jvmTest :generator:cli:jvmTest :generator:web:compileKotlinWasmJs
```

`TemplateModulesCoverageTest`, `ModuleCatalogTest`, `ModuleDependenciesContractTest` and
`TemplateMarkersLintTest` fail when a module is only partly registered.
