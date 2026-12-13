package com.kmpstarter.generator_web.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ModuleGroup
import com.kmpstarter.generator_domain.ModuleOption
import com.kmpstarter.generator_web.platform.Sfx
import com.kmpstarter.generator_web.presentation.GeneratorUiState
import com.kmpstarter.generator_web.presentation.GeneratorViewModel
import com.kmpstarter.generator_web.ui.theme.motion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModulesStep(state: GeneratorUiState, viewModel: GeneratorViewModel, columns: Int) {
    val settings = LocalAppSettings.current
    val resolution = state.resolution
    val optional = ModuleCatalog.optionalOptions()
    val query = state.query.trim()
    val visible = optional.filter { option ->
        query.isEmpty() || listOf(option.label, option.description, option.id, option.group.label)
            .any { it.contains(query, ignoreCase = true) }
    }
    val optionalCount = resolution.modules.count { ModuleCatalog.optionFor(it)?.required == false }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        PageIntro(
            title = "Pick your modules",
            body = "Required modules are always in. Anything a module needs is added for you.",
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search modules") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (state.query.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                AssistChip(
                    onClick = {
                        settings.play(Sfx.SELECT)
                        viewModel.selectAllModules()
                    },
                    label = { Text("All optional") },
                    leadingIcon = { Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                )
                AssistChip(
                    onClick = {
                        settings.play(Sfx.DESELECT)
                        viewModel.selectRequiredOnly()
                    },
                    label = { Text("Required only") },
                    leadingIcon = { Icon(Icons.Rounded.RemoveDone, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${resolution.modules.size} modules, $optionalCount optional",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        RequiredModules()

        if (visible.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.SearchOff, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(40.dp))
                Text("No module matches \"$query\"", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { viewModel.onQueryChange("") }) { Text("Clear search") }
            }
        }

        visible.groupBy { it.group }.forEach { (group, options) ->
            val groupModules = optional.filter { it.group == group }.map { it.module }
            val pickedCount = groupModules.count { it in state.selected }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.animateContentSize(motion(tween(200)))) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(group.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text(group.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (groupModules.size > 1) {
                        Text(
                            text = "Select all",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TriStateCheckbox(
                            state = when (pickedCount) {
                                0 -> ToggleableState.Off
                                groupModules.size -> ToggleableState.On
                                else -> ToggleableState.Indeterminate
                            },
                            onClick = {
                                val picked = viewModel.toggleGroup(group)
                                settings.play(if (picked) Sfx.SELECT else Sfx.DESELECT)
                            },
                        )
                    }
                }
                options.chunked(columns).forEach { row ->
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        row.forEach { option ->
                            ModuleCard(
                                option = option,
                                selected = option.module in state.selected,
                                neededBy = resolution.autoAdded[option.module]
                                    ?.takeIf { option.module !in state.selected }
                                    ?.let { ModuleCatalog.labelFor(it) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                onClick = {
                                    when (viewModel.toggleModule(option.module)) {
                                        true -> settings.play(Sfx.SELECT)
                                        false -> settings.play(Sfx.DESELECT)
                                        null -> settings.play(Sfx.ERROR)
                                    }
                                },
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleCard(
    option: ModuleOption,
    selected: Boolean,
    neededBy: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val included = selected || neededBy != null
    SelectableCard(selected = selected, tinted = neededBy != null, onClick = onClick, modifier = modifier) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(option.module.icon, active = included)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(option.label, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = option.id,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SelectionMark(included)
        }
        Text(
            text = option.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        AnimatedVisibility(
            visible = neededBy != null,
            enter = expandVertically(motion(tween(200))) + fadeIn(motion(tween(200))),
            exit = shrinkVertically(motion(tween(160))) + fadeOut(motion(tween(120))),
        ) {
            Pill(
                text = "Added: needed by ${neededBy.orEmpty()}",
                icon = Icons.Rounded.Link,
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RequiredModules() {
    var expanded by remember { mutableStateOf(false) }
    val required = ModuleCatalog.options.filter { it.required }
    SelectableCard(selected = false, onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("${required.size} required modules", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Foundation, core app stack, resources, navigation and locale.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Hide" else "Show",
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(motion(tween(220))) + fadeIn(motion(tween(220))),
            exit = shrinkVertically(motion(tween(180))) + fadeOut(motion(tween(140))),
        ) {
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                required.forEach { option ->
                    Pill(
                        text = "${option.group.label} · ${option.label}",
                        icon = option.module.icon,
                        container = MaterialTheme.colorScheme.surfaceContainerHighest,
                        content = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
