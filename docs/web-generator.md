---
comments: false
icon: lucide/wand-sparkles
---

# Web Generator

!!! warning "Alpha"
    The web generator is in **alpha**. If a generated project doesn't build, please [open a GitHub issue](https://github.com/DevAtrii/Kmp-Starter-Template/issues) with the options you picked.

Create a new KMP Starter project in your browser. Nothing to install: pick your options, then download the project as a zip.

[Open the web generator](https://starter.atherio.dev/generator/){ .md-button .md-button--primary target="_blank" rel="noopener" }

## What it does

The web generator asks the same questions as `starter create` and builds the same project:

1. **Project**: app name, package name, the name of your first feature, and the mode:
    - **Library**: starter modules come from Maven Central (`io.github.devatrii`).
    - **Module**: starter modules are copied into the project as source, so you can change them.
2. **Modules**: pick the optional modules (purchases, analytics, remote config, notifications, database). Required modules are always included, and the modules a pick needs are added for you, with the reason shown.
3. **Options**: keep or drop the GitHub workflows.
4. **Review**: check everything before generating.
5. **Download**: the project is built in your browser and downloaded as `<AppName>.zip`.

Then unzip it and build:

```bash
unzip MyApp.zip -d MyApp
cd MyApp
./gradlew :androidApp:assembleDebug
```

Open `iosApp/iosApp.xcodeproj` in Xcode to run on iOS.

## Browser support

The generator is a Compose Multiplatform app built for WebAssembly. It needs a browser with WebAssembly garbage collection:

- Chrome or Edge 119+
- Firefox 120+
- Safari 18.2+

On older browsers it shows a message with the CLI command to use instead.

## Existing projects

The web generator only **creates** new projects. To add starter modules to a project you already have, or to remove or upgrade them, use the [CLI](getting-started.md#add-libraries-to-an-existing-project).

## Run it locally

From the template repository:

```bash
./gradlew :generator:web:bundleLocalSource :generator:web:wasmJsBrowserDevelopmentRun
```

`bundleLocalSource` packs your checkout as the template, so the local generator builds projects from your own changes. Add `?demo` to the URL to try the UI without generating anything.
