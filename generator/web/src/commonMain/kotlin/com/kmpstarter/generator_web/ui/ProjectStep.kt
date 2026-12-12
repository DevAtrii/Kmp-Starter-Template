package com.kmpstarter.generator_web.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.description
import com.kmpstarter.generator_domain.label
import com.kmpstarter.generator_web.platform.Sfx
import com.kmpstarter.generator_web.presentation.GeneratorUiState
import com.kmpstarter.generator_web.presentation.GeneratorViewModel
import com.kmpstarter.generator_web.ui.theme.motion

@Composable
fun ProjectStep(state: GeneratorUiState, viewModel: GeneratorViewModel, compact: Boolean, onSubmit: () -> Unit) {
    val settings = LocalAppSettings.current
    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
        PageIntro(
            title = "Name your app",
            body = "These become the project name, its Kotlin package and the first feature module. You can rename them later.",
        )

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            InputField(
                value = state.appName,
                onValueChange = viewModel::onAppNameChange,
                label = "App name",
                icon = Icons.Rounded.Apps,
                placeholder = "My Notes",
                error = state.appNameError.takeIf { state.showErrors || state.appName.isNotEmpty() },
                hint = "Shown under the app icon. Letters, numbers and spaces.",
                capitalization = KeyboardCapitalization.Words,
                onDone = onSubmit,
            )
            InputField(
                value = state.packageName,
                onValueChange = viewModel::onPackageChange,
                label = "Package name",
                icon = Icons.Rounded.Code,
                placeholder = "com.example.mynotes",
                error = state.packageError.takeIf { state.showErrors || state.packageName.isNotEmpty() },
                hint = if (state.packageEdited) "Lowercase, at least two parts, like com.company.app." else "Suggested from the app name.",
                suggested = !state.packageEdited && state.packageName.isNotEmpty(),
                onReset = viewModel::resetPackage.takeIf { state.packageEdited },
                keyboardType = KeyboardType.Uri,
                onDone = onSubmit,
            )
            InputField(
                value = state.featureName,
                onValueChange = viewModel::onFeatureChange,
                label = "First feature",
                icon = Icons.Rounded.Extension,
                placeholder = "notes",
                error = state.featureError.takeIf { state.showErrors || state.featureName.isNotEmpty() },
                hint = state.featureName.takeIf { it.isNotBlank() && state.featureError == null }
                    ?.let { "Creates features/$it with data, domain and presentation modules." }
                    ?: "A starting feature module, in kebab-case.",
                suggested = !state.featureEdited && state.featureName.isNotEmpty(),
                onReset = viewModel::resetFeature.takeIf { state.featureEdited },
                onDone = onSubmit,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("Project mode")
            val modes = listOf(ProjectMode.LIB to Icons.Rounded.Inventory2, ProjectMode.MODULE to Icons.Rounded.AccountTree)
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    modes.forEach { (mode, icon) ->
                        ModeCard(mode, icon, selected = state.mode == mode, modifier = Modifier.fillMaxWidth()) {
                            if (state.mode != mode) settings.play(Sfx.SELECT)
                            viewModel.onModeChange(mode)
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    modes.forEach { (mode, icon) ->
                        ModeCard(mode, icon, selected = state.mode == mode, modifier = Modifier.weight(1f)) {
                            if (state.mode != mode) settings.play(Sfx.SELECT)
                            viewModel.onModeChange(mode)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    placeholder: String,
    error: String?,
    hint: String,
    onDone: () -> Unit,
    suggested: Boolean = false,
    onReset: (() -> Unit)? = null,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = true,
        isError = error != null,
        shape = MaterialTheme.shapes.small,
        supportingText = { Text(error ?: hint) },
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = ImeAction.Next,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onNext = { onDone() }, onDone = { onDone() }),
        trailingIcon = when {
            onReset != null -> {
                {
                    IconButton(onClick = onReset) {
                        Icon(Icons.Rounded.Restore, contentDescription = "Use the suggestion")
                    }
                }
            }

            suggested -> {
                { Icon(Icons.Rounded.AutoAwesome, contentDescription = "Suggested", tint = MaterialTheme.colorScheme.primary) }
            }

            else -> null
        },
    )
}

@Composable
private fun ModeCard(
    mode: ProjectMode,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    SelectableCard(selected = selected, onClick = onClick, modifier = modifier) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(mode.label, style = MaterialTheme.typography.titleMedium)
                    if (mode == ProjectMode.LIB) Pill("Recommended")
                }
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SelectionMark(selected)
        }
    }
}

/** Filled check when [selected], empty circle otherwise, with a pop between them. */
@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Icon(
            Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
        )
        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(motion(tween(180)), initialScale = 0.3f) + fadeIn(motion(tween(120))),
            exit = scaleOut(motion(tween(140)), targetScale = 0.3f) + fadeOut(motion(tween(120))),
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
