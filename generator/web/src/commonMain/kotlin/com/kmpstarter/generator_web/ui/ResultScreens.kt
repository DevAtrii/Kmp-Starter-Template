package com.kmpstarter.generator_web.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmpstarter.generator_domain.GenerateStep
import com.kmpstarter.generator_web.presentation.Generation
import com.kmpstarter.generator_web.presentation.GeneratorUiState
import com.kmpstarter.generator_web.ui.theme.LocalReducedMotion
import com.kmpstarter.generator_web.ui.theme.motion

@Composable
fun GeneratingScreen(running: Generation.Running) {
    val steps = GeneratorUiState.WEB_STEPS
    val finished = running.done.size
    val progress by animateFloatAsState(
        targetValue = (finished.toFloat() / steps.size).coerceIn(0f, 1f),
        animationSpec = motion(tween(300, easing = FastOutSlowInEasing)),
        label = "progress",
    )
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        PageIntro(
            title = "Building your project",
            body = "Getting the starter source and shaping it around your answers. This takes a few seconds.",
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            drawStopIndicator = {},
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            steps.forEach { step ->
                StepRow(
                    step = step,
                    status = when {
                        step in running.done -> StepStatus.DONE
                        step == running.current -> StepStatus.ACTIVE
                        else -> StepStatus.PENDING
                    },
                )
            }
        }
    }
}

private enum class StepStatus { PENDING, ACTIVE, DONE }

@Composable
private fun StepRow(step: GenerateStep, status: StepStatus) {
    val reduced = LocalReducedMotion.current
    val alpha by animateFloatAsState(
        targetValue = if (status == StepStatus.PENDING) 0.45f else 1f,
        animationSpec = motion(tween(250)),
        label = "stepAlpha",
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).graphicsLayer { this.alpha = alpha },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = status,
                transitionSpec = {
                    (fadeIn(motion(reduced, tween(180))) + scaleIn(motion(reduced, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)), initialScale = 0.4f)) togetherWith
                        fadeOut(motion(reduced, tween(120)))
                },
                label = "stepIcon",
            ) { current ->
                when (current) {
                    StepStatus.PENDING -> Icon(Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                    StepStatus.ACTIVE -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.5.dp)
                    StepStatus.DONE -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Icon(
            imageVector = step.icon,
            contentDescription = null,
            tint = if (status == StepStatus.PENDING) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = step.message,
            style = if (status == StepStatus.ACTIVE) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun ReadyScreen(
    ready: Generation.Ready,
    state: GeneratorUiState,
    onDownload: () -> Unit,
    onEdit: () -> Unit,
    onStartOver: () -> Unit,
    onOpenDocs: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val folder = ready.fileName.removeSuffix(".zip")
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SuccessBadge(modifier = Modifier.padding(top = 8.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${state.appName.trim()} is ready", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                text = "${ready.fileName}  ·  ${formatSize(ready.zip.size)}. The download started; if it didn't, use the button.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onDownload) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Download zip", modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Change answers", modifier = Modifier.padding(start = 8.dp))
            }
        }
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("Next steps")
            NextStep(1, "Unzip it into its own folder (the zip has no top folder) and build the Android app:")
            CodeBlock(
                text = "unzip ${ready.fileName} -d $folder\ncd $folder\n./gradlew :androidApp:assembleDebug",
                onCopy = onCopy,
            )
            NextStep(2, "Open the folder in Android Studio or IntelliJ IDEA.")
            NextStep(3, "For iOS, open iosApp/iosApp.xcodeproj in Xcode and run it.")
            NextStep(4, "Add API keys (RevenueCat, Mixpanel, Firebase) as the docs describe.")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onOpenDocs) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Read the docs", modifier = Modifier.padding(start = 6.dp))
            }
            TextButton(onClick = onStartOver) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Start over", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun NextStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(24.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text("$number", style = MaterialTheme.typography.labelMedium)
            }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

/** A filled circle that springs in, then a check that draws itself. */
@Composable
private fun SuccessBadge(modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val circle = remember { Animatable(if (reduced) 1f else 0f) }
    val check = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect
        circle.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect
        kotlinx.coroutines.delay(180)
        check.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }
    val container = MaterialTheme.colorScheme.primary
    val mark = MaterialTheme.colorScheme.onPrimary
    val halo = MaterialTheme.colorScheme.primaryContainer
    Canvas(modifier = modifier.size(96.dp)) {
        val radius = size.minDimension / 2
        drawCircle(color = halo, radius = radius * circle.value)
        drawCircle(color = container, radius = radius * 0.72f * circle.value)
        val path = Path().apply {
            moveTo(size.width * 0.34f, size.height * 0.51f)
            lineTo(size.width * 0.45f, size.height * 0.62f)
            lineTo(size.width * 0.67f, size.height * 0.40f)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val partial = Path()
        measure.getSegment(0f, measure.length * check.value, partial, true)
        drawPath(
            path = partial,
            color = mark,
            style = Stroke(width = size.minDimension * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun FailedScreen(
    failed: Generation.Failed,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onOpenCliDocs: () -> Unit,
    onReport: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("The project couldn't be generated", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text(failed.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
        Text(
            text = "Try again, or use the CLI, which does the same thing on your machine: npm install -g @devatrii/starter, then starter create.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Try again", modifier = Modifier.padding(start = 8.dp))
            }
            FilledTonalButton(onClick = onEdit) { Text("Change answers") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onOpenCliDocs) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("CLI guide", modifier = Modifier.padding(start = 6.dp))
            }
            TextButton(onClick = onReport) {
                Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Report an issue", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

private fun formatSize(bytes: Int): String = when {
    bytes >= 1024 * 1024 -> "${(bytes / 1024.0 / 1024.0 * 10).toInt() / 10.0} MB"
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
