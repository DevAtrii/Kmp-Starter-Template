package com.kmpstarter.generator_web.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.ProjectReview
import com.kmpstarter.generator_web.platform.Sfx
import com.kmpstarter.generator_web.presentation.GeneratorUiState
import com.kmpstarter.generator_web.presentation.GeneratorViewModel
import com.kmpstarter.generator_web.presentation.WizardStep
import com.kmpstarter.generator_web.ui.theme.LocalReducedMotion
import com.kmpstarter.generator_web.ui.theme.motion

@Composable
fun ReviewStep(state: GeneratorUiState, viewModel: GeneratorViewModel, onCopy: (String) -> Unit) {
    val settings = LocalAppSettings.current
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        PageIntro(
            title = "Review and generate",
            body = "Everything runs in your browser. Nothing is uploaded.",
        )

        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                ProjectReview.rows(state.toProject(), output = state.zipFileName).forEachIndexed { index, (label, value) ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    val target = when (label) {
                        "App name", "Package", "Mode", "Feature" -> WizardStep.PROJECT
                        "Modules" -> WizardStep.MODULES
                        else -> null
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = reviewRowIcon(label),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 12.dp).size(20.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(96.dp),
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (target != null) {
                            TextButton(onClick = {
                                settings.play(Sfx.BACK)
                                viewModel.goTo(target)
                            }) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Edit", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("Options")
            SelectableCard(
                selected = false,
                onClick = {
                    settings.play(if (state.includeWorkflows) Sfx.DESELECT else Sfx.SELECT)
                    viewModel.onWorkflowsChange(!state.includeWorkflows)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconTile(Icons.Rounded.PlayCircle, active = state.includeWorkflows)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Include GitHub workflows", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Adds the template's GitHub Actions for building and releasing the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.includeWorkflows,
                        onCheckedChange = {
                            settings.play(if (it) Sfx.SELECT else Sfx.DESELECT)
                            viewModel.onWorkflowsChange(it)
                        },
                    )
                }
            }
        }

        ModuleChips(state)

        SettingsPreview(state, onCopy)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModuleChips(state: GeneratorUiState) {
    val resolution = state.resolution
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Modules")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            resolution.modules.forEach { module ->
                val option = ModuleCatalog.optionFor(module) ?: return@forEach
                val label = "${option.group.label} · ${option.label}"
                val icon = module.icon
                when {
                    option.required -> Pill(
                        text = label,
                        icon = icon,
                        container = MaterialTheme.colorScheme.surfaceContainerHighest,
                        content = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    module in resolution.autoAdded -> Pill(
                        text = label,
                        icon = icon,
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.onTertiaryContainer,
                    )

                    else -> Pill(
                        text = label,
                        icon = icon,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsPreview(state: GeneratorUiState, onCopy: (String) -> Unit) {
    val reduced = LocalReducedMotion.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Project files")
        CodeBlock(
            title = "settings.gradle.kts",
            text = state.settingsIncludes().joinToString("\n") { "include(\"$it\")" },
            onCopy = onCopy,
        )
        val artifacts = state.mavenArtifacts()
        AnimatedContent(
            targetState = state.mode,
            transitionSpec = { fadeIn(motion(reduced, tween(200))) togetherWith fadeOut(motion(reduced, tween(150))) },
            label = "artifacts",
        ) { mode ->
            if (mode == ProjectMode.LIB && artifacts.isNotEmpty()) {
                CodeBlock(
                    title = "Starter libraries from Maven Central (io.github.devatrii)",
                    text = artifacts.joinToString("\n"),
                    onCopy = onCopy,
                )
            } else {
                Text(
                    text = "Module mode copies every starter module into the project as source.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Live summary beside the wizard on wide screens. */
@Composable
fun PreviewPane(state: GeneratorUiState, onCopy: (String) -> Unit, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("Live preview")
                AnimatedContent(
                    targetState = state.appName.ifBlank { "Your app" },
                    transitionSpec = { fadeIn(motion(reduced, tween(150))) togetherWith fadeOut(motion(reduced, tween(100))) },
                    label = "previewName",
                ) { name ->
                    Text(name, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = state.packageName.ifBlank { "com.example.app" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ModuleChips(state)
            SettingsPreview(state, onCopy)
        }
    }
}
