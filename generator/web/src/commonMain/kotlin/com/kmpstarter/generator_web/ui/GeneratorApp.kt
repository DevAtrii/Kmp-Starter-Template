package com.kmpstarter.generator_web.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kmpstarter.generator_web.platform.Sfx
import com.kmpstarter.generator_web.platform.WebPlatform
import com.kmpstarter.generator_web.presentation.Generation
import com.kmpstarter.generator_web.presentation.GeneratorUiState
import com.kmpstarter.generator_web.presentation.GeneratorViewModel
import com.kmpstarter.generator_web.presentation.WizardStep
import com.kmpstarter.generator_web.ui.background.ModuleFieldBackground
import com.kmpstarter.generator_web.ui.background.PointerTracker
import com.kmpstarter.generator_web.ui.background.trackPointer
import com.kmpstarter.generator_web.ui.theme.GeneratorTheme
import com.kmpstarter.generator_web.ui.theme.LocalReducedMotion
import com.kmpstarter.generator_web.ui.theme.motion

private val CompactWidth = 600.dp
private val ExpandedWidth = 1080.dp
private val WizardMaxWidth = 760.dp
private val PreviewWidth = 360.dp

@Composable
fun GeneratorApp(viewModel: GeneratorViewModel, platform: WebPlatform) {
    val settings = remember(platform) { AppSettings(platform) }
    val dark = settings.darkOverride ?: isSystemInDarkTheme()
    CompositionLocalProvider(
        LocalAppSettings provides settings,
        LocalReducedMotion provides platform.prefersReducedMotion,
    ) {
        GeneratorTheme(dark = dark) {
            val state = viewModel.state
            val pointer = remember { PointerTracker() }
            GenerationEffects(state, platform)
            // Text and icons default to the theme's on-background color (no Surface at the root anymore).
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                Box(modifier = Modifier.fillMaxSize().trackPointer(pointer)) {
                    ModuleFieldBackground(
                        pointer = pointer,
                        background = MaterialTheme.colorScheme.background,
                        dark = dark,
                        animate = !platform.prefersReducedMotion,
                        // Own layer: the per-frame redraw stays in the background.
                        modifier = Modifier.graphicsLayer(),
                    )
                    // Own layer too, so the UI isn't re-drawn on every background frame.
                    BoxWithConstraints(modifier = Modifier.fillMaxSize().graphicsLayer()) {
                        val compact = maxWidth < CompactWidth
                        val expanded = maxWidth >= ExpandedWidth
                        Column(modifier = Modifier.fillMaxSize()) {
                            TopBar(dark = dark, compact = compact, onOpenDocs = { platform.openUrl(DOCS_URL) })
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(
                                        start = if (compact) 0.dp else 24.dp,
                                        end = if (compact) 0.dp else 24.dp,
                                        bottom = if (compact) 0.dp else 24.dp,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                            ) {
                                Wizard(
                                    state = state,
                                    viewModel = viewModel,
                                    platform = platform,
                                    compact = compact,
                                    modifier = Modifier.widthIn(max = WizardMaxWidth).weight(1f, fill = false).fillMaxHeight(),
                                )
                                AnimatedVisibility(
                                    visible = expanded && state.generation is Generation.Idle,
                                    enter = fadeIn(motion(tween(250))) + slideInHorizontally(motion(tween(300))) { it / 6 },
                                    exit = fadeOut(motion(tween(200))),
                                ) {
                                    PreviewPane(
                                        state = state,
                                        onCopy = platform::copyToClipboard,
                                        modifier = Modifier.width(PreviewWidth).fillMaxHeight(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Downloads the zip and plays a sound when a generation ends. */
@Composable
private fun GenerationEffects(state: GeneratorUiState, platform: WebPlatform) {
    val settings = LocalAppSettings.current
    val generation = state.generation
    LaunchedEffect(generation) {
        when (generation) {
            is Generation.Ready -> {
                settings.play(Sfx.SUCCESS)
                platform.download(generation.fileName, generation.zip)
            }

            is Generation.Failed -> settings.play(Sfx.ERROR)
            else -> Unit
        }
    }
}

/** What the wizard area shows; its order drives the slide direction. */
private sealed class Screen(val order: Int) {
    data class Step(val step: WizardStep) : Screen(step.ordinal)
    data object Generating : Screen(10)
    data object Ready : Screen(11)
    data object Failed : Screen(11)
}

private fun GeneratorUiState.screen(): Screen = when (generation) {
    Generation.Idle -> Screen.Step(step)
    is Generation.Running -> Screen.Generating
    is Generation.Ready -> Screen.Ready
    is Generation.Failed -> Screen.Failed
}

@Composable
private fun Wizard(
    state: GeneratorUiState,
    viewModel: GeneratorViewModel,
    platform: WebPlatform,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val settings = LocalAppSettings.current
    val reduced = LocalReducedMotion.current
    val next = {
        val wasReview = state.step == WizardStep.REVIEW
        if (viewModel.next()) settings.play(if (wasReview) Sfx.TAP else Sfx.NEXT) else settings.play(Sfx.ERROR)
    }
    val back = {
        settings.play(Sfx.BACK)
        viewModel.back()
    }
    val idle = state.generation is Generation.Idle

    Surface(
        modifier = modifier,
        shape = if (compact) MaterialTheme.shapes.extraSmall else MaterialTheme.shapes.large,
        color = if (compact) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.82f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.9f)
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (compact) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column {
            Stepper(
                state = state,
                compact = compact,
                onStepClick = { step ->
                    if (!idle || step == state.step) return@Stepper
                    val forward = step.ordinal > state.step.ordinal
                    if (viewModel.goTo(step)) settings.play(if (forward) Sfx.NEXT else Sfx.BACK) else settings.play(Sfx.ERROR)
                },
                modifier = Modifier.padding(horizontal = if (compact) 16.dp else 32.dp, vertical = 20.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            AnimatedContent(
                targetState = state.screen(),
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    if (reduced) {
                        ContentTransform(fadeIn(tween(0)), fadeOut(tween(0)))
                    } else {
                        val forward = targetState.order >= initialState.order
                        val direction = if (forward) 1 else -1
                        (slideInHorizontally(tween(320)) { width -> direction * width / 8 } + fadeIn(tween(260, delayMillis = 60)))
                            .togetherWith(slideOutHorizontally(tween(260)) { width -> -direction * width / 8 } + fadeOut(tween(160)))
                    }
                },
                contentKey = { it::class.simpleName + (it as? Screen.Step)?.step?.name },
                label = "wizardScreen",
            ) { screen ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (compact) 16.dp else 32.dp, vertical = 28.dp),
                ) {
                    when (screen) {
                        is Screen.Step -> when (screen.step) {
                            WizardStep.PROJECT -> ProjectStep(state, viewModel, compact, onSubmit = next)
                            WizardStep.MODULES -> ModulesStep(state, viewModel, columns = if (compact) 1 else 2)
                            WizardStep.REVIEW -> ReviewStep(state, viewModel, onCopy = platform::copyToClipboard)
                        }

                        Screen.Generating -> (state.generation as? Generation.Running)?.let { GeneratingScreen(it) }
                        Screen.Ready -> (state.generation as? Generation.Ready)?.let { ready ->
                            ReadyScreen(
                                ready = ready,
                                state = state,
                                onDownload = {
                                    settings.play(Sfx.TAP)
                                    platform.download(ready.fileName, ready.zip)
                                },
                                onEdit = {
                                    settings.play(Sfx.BACK)
                                    viewModel.editAgain()
                                },
                                onStartOver = {
                                    settings.play(Sfx.BACK)
                                    viewModel.startOver()
                                },
                                onOpenDocs = { platform.openUrl(DOCS_URL) },
                                onCopy = platform::copyToClipboard,
                            )
                        }

                        Screen.Failed -> (state.generation as? Generation.Failed)?.let { failed ->
                            FailedScreen(
                                failed = failed,
                                onRetry = {
                                    settings.play(Sfx.TAP)
                                    viewModel.generate()
                                },
                                onEdit = {
                                    settings.play(Sfx.BACK)
                                    viewModel.editAgain()
                                },
                                onOpenCliDocs = { platform.openUrl(CLI_DOCS_URL) },
                                onReport = { platform.openUrl(ISSUES_URL) },
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = idle,
                enter = slideInVertically(motion(tween(250))) { it } + fadeIn(motion(tween(200))),
                exit = slideOutVertically(motion(tween(200))) { it } + fadeOut(motion(tween(150))),
            ) {
                NavBar(state = state, compact = compact, onBack = back, onNext = next)
            }
        }
    }
}

@Composable
private fun NavBar(state: GeneratorUiState, compact: Boolean, onBack: () -> Unit, onNext: () -> Unit) {
    val reduced = LocalReducedMotion.current
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 16.dp else 32.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(visible = state.step != WizardStep.PROJECT, enter = fadeIn(motion(tween(150))), exit = fadeOut(motion(tween(150)))) {
                TextButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Back", modifier = Modifier.padding(start = 8.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            val label = when (state.step) {
                WizardStep.PROJECT -> "Choose modules"
                WizardStep.MODULES -> "Review"
                WizardStep.REVIEW -> "Generate project"
            }
            Button(
                onClick = onNext,
                modifier = Modifier.height(48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp),
            ) {
                AnimatedContent(
                    targetState = label,
                    transitionSpec = {
                        (fadeIn(motion(reduced, tween(180))) + slideInVertically(motion(reduced, tween(220))) { it / 2 }) togetherWith
                            (fadeOut(motion(reduced, tween(120))) + slideOutVertically(motion(reduced, tween(160))) { -it / 2 })
                    },
                    label = "nextLabel",
                ) { text ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text)
                        Icon(
                            imageVector = if (text == "Generate project") Icons.Rounded.RocketLaunch else Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.padding(start = 8.dp).size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stepper(
    state: GeneratorUiState,
    compact: Boolean,
    onStepClick: (WizardStep) -> Unit,
    modifier: Modifier = Modifier,
) {
    val generating = state.generation !is Generation.Idle
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WizardStep.entries.forEachIndexed { index, step ->
            val done = generating || step.ordinal < state.step.ordinal
            val current = !generating && step == state.step
            StepDot(
                number = index + 1,
                title = step.title,
                done = done,
                current = current,
                showTitle = !compact || current,
                onClick = { onStepClick(step) },
            )
            if (index < WizardStep.entries.lastIndex) {
                val fill by animateFloatAsState(
                    targetValue = if (generating || step.ordinal < state.step.ordinal) 1f else 0f,
                    animationSpec = motion(tween(400)),
                    label = "connector",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                        .height(3.dp),
                ) {
                    Surface(modifier = Modifier.fillMaxSize(), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {}
                    Surface(
                        modifier = Modifier.fillMaxHeight().fillMaxWidth(fill),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun StepDot(
    number: Int,
    title: String,
    done: Boolean,
    current: Boolean,
    showTitle: Boolean,
    onClick: () -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = when {
            done || current -> colors.primary
            else -> colors.surfaceContainerHighest
        },
        animationSpec = motion(tween(250)),
        label = "dotColor",
    )
    val content = if (done || current) colors.onPrimary else colors.onSurfaceVariant
    val scale by animateFloatAsState(
        targetValue = if (current) 1.08f else 1f,
        animationSpec = motion(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)),
        label = "dotScale",
    )
    Surface(onClick = onClick, shape = CircleShape, color = Color.Transparent, contentColor = colors.onSurface) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = container,
                contentColor = content,
                modifier = Modifier.size(StepDotSize).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = done,
                        transitionSpec = { fadeIn(motion(reduced, tween(150))) togetherWith fadeOut(motion(reduced, tween(100))) },
                        label = "dotContent",
                    ) { isDone ->
                        if (isDone) {
                            Icon(Icons.Rounded.Check, contentDescription = "Done", modifier = Modifier.size(18.dp))
                        } else {
                            Text("$number", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if (showTitle) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (current || done) colors.onSurface else colors.onSurfaceVariant,
                )
            }
        }
    }
}

private val StepDotSize: Dp = 30.dp
