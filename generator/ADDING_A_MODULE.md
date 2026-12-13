# Adding a starter module

Follow these steps whenever you add a module under `starter/` or `features/`, so that `starter create`,
`starter include`/`exclude`/`upgrade` and the web generator all support it. The CLI and the web generator
both read the module list from `generator/domain`. Neither has its own list, so registering the module
there is enough for both, apart from the web icon in step 4.

Tests and the compiler catch most missed steps. Run them before you open a pull request:

```bash
./gradlew :generator:domain:jvmTest :generator:data:jvmTest :generator:cli:jvmTest :generator:web:compileKotlinWasmJs
```

## 1. Template

- Add `include(":features:<name>")` (or `:starter:...`) to the root `settings.gradle.kts`.
- Use only `projects.*` accessors for dependencies on other starter modules. The generator rewrites them
  to `libs.starter.*` in library mode.
- If the module is **optional** and `composeApp` references it (Koin entries, init calls, navigation,
  whole files), wrap every reference in markers so the generator can remove it when the module isn't picked:

  ```kotlin
  // starter:module feature-foo-data begin
  initFoo()
  // starter:module feature-foo-data end
  ```

  A file that only exists for the module gets `// starter:module feature-foo-data file` above `package`.
  The id is the module's Maven artifact id (step 2). `TemplateMarkersLintTest` checks that markers are
  balanced, that each id is an optional module, and that removing each optional module leaves no
  reference behind.

## 2. Generator domain: `generator/domain/.../StarterProject.kt`

- Add a `data object` under `StarterModules` in the right group (`Features.Foo.Data`, `Starter.Ui.X`, …).
  The object's path gives the Gradle path, folder, accessor and artifact id. Override
  `moduleGradlePath()`, `moduleFilePath()`, `moduleGradleDep()` and `mavenArtifactId()` only when the
  folder name doesn't follow the pattern (see `Analytics.DataFirebase` and `RemoteConfig.*`).
- Set `packageName` to the module's base package (`com.kmpstarter.feature_foo_data`).
- `dependencies()` must list exactly the starter modules its `build.gradle.kts` uses through
  `projects.*`. `ModuleDependenciesContractTest` compares the two.
- `koinModules()` lists the Koin module values the app must load for it.
- Add it to `StarterModules.all()`. If every project needs it, also add it to `required()`.

## 3. Generator catalog: `generator/domain/.../ModuleCatalog.kt`

- Add an `option(...)` with a short `label`, a one-sentence `description` (shown in the CLI picker and
  on the web cards), its `group`, and `required = true` if it's in `required()`.
- A new `ModuleGroup` needs a `label` there and an icon in step 4.
- `ModuleCatalogTest` fails if a module is missing from the catalog or listed twice, or if a
  description is empty.

## 4. Web generator: `generator/web/.../ui/AppIcons.kt`

- Add a branch for the module to `StarterModules.icon`, and for a new group to `ModuleGroup.icon`,
  using a `Icons.Rounded.*` icon from material-icons-extended. These `when`s have no `else` on purpose,
  so the web build fails until the module has an icon.
- Nothing else in the web app lists modules: cards, search, auto-added badges, the review summary
  and the `settings.gradle.kts` preview all come from `ModuleCatalog`.

## 5. Publishing and library mode

- **Published to Maven**: add the Gradle path to `PUBLISHABLE_MODULE_PATHS` and its artifact id to
  `mavenArtifactId()` in `build-logic/plugins/src/main/kotlin/KmpLibraryPublishPlugin.kt`, and add the
  path to `LIB_MODE_DELETABLE_MODULES` in `generator/domain/.../StarterProjectsRepository.kt`.
- **Not published** (always copied in as source): add the path to `LOCAL_MODULES` there instead.
- `TemplateModulesCoverageTest` checks that `settings.gradle.kts` and `StarterModules.all()` list the
  same modules, that each module is either published or local, and that published artifact ids match
  what the generator writes into `libs.versions.toml`.
- A published module reaches library-mode projects only after a release, so new projects that pick it
  need a template release that includes it (see "Release order" below).

## 6. Docs

- Add the module to `docs/modules.md`, plus a page under `docs/features/` if it's a feature, and add
  that page to the nav in `zensical.toml`.
- Add its Maven coordinates to the "Libraries" list in `README.md` if it's published.

## 7. Check by hand

- `RealTemplateGenerateTest` and `ExistingProjectFlowsTest` (in `:generator:data:jvmTest`) generate
  from this checkout and fail when a project still references a module that was left out or removed.
- `.github/scripts/generator-compile-gate.sh` generates module-mode projects (required only, each
  optional group alone, and everything) and builds them with Gradle. Add the new module's ids to
  its group's line in the script. CI runs it on pull requests that touch the template or
  the generator; run it locally before a release.
- CLI: `./gradlew :generator:cli:assembleStarterCliNpm`, then
  `node generator/cli/npm-package/bin/starter.js create --zip <zip of this repo>` (`git archive HEAD`).
  Pick only the new module, and build the result in both Library and Module mode.
- CLI on an existing project: `starter include --module <id>`, then `starter exclude --module <id>`.
- Web: commit the template change, run `./gradlew :generator:web:bundleLocalSource` (it bundles
  `git archive HEAD` the way the docs workflow bundles a release), then
  `./gradlew :generator:web:wasmJsBrowserDevelopmentRun` and open `http://localhost:8080/`.
  Find the card under its group, select it, check the auto-added badges for its dependencies and
  the Review step, then generate and build the downloaded zip. `?demo` skips real generation.

## Release order

The generator only offers template versions between `MIN_VERSION` and `MAX_VERSION` in
`generator/data/.../interfaces/StarterProjectSourceCodeProvider.kt`. Release the template with the
new module first, then raise `MAX_VERSION` to that version, so the CLI and the web generator never
point at a module that the selected template doesn't have yet.

`MIN_VERSION` is 0.7.0, the first template with `// starter:module` markers. Only raise it when
generated projects need something older templates lack. Upgrading an existing project still fetches
its own (older) version as the baseline, because an exact version is not limited by the range.
