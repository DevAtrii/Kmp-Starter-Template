package com.kmpstarter.generator_web.ui.background

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import com.kmpstarter.generator_web.ui.theme.Brand
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Where the pointer is and the ripples its clicks started. Read every frame, so plain fields, not state. */
class PointerTracker {
    var position: Offset = Offset.Unspecified
    internal val ripples = ArrayList<Ripple>()

    internal fun press(at: Offset) {
        position = at
        if (ripples.size >= MAX_RIPPLES) ripples.removeAt(0)
        ripples += Ripple(at)
    }

    private companion object {
        const val MAX_RIPPLES = 5
    }
}

internal class Ripple(val center: Offset) {
    var age = 0f
}

/**
 * Follows the pointer over everything inside, without consuming events, so the background can react
 * to the mouse while the UI on top keeps working.
 */
fun Modifier.trackPointer(tracker: PointerTracker): Modifier = pointerInput(tracker) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            when (event.type) {
                PointerEventType.Exit -> tracker.position = Offset.Unspecified
                PointerEventType.Press -> tracker.press(change.position)
                PointerEventType.Release ->
                    tracker.position = if (change.type == PointerType.Touch) Offset.Unspecified else change.position
                else -> tracker.position = change.position
            }
        }
    }
}

/**
 * The page background: soft brand-colored light, a dot grid and a drifting graph of "modules" linked
 * like a dependency graph. Modules near the pointer light up, link to it and move out of its way;
 * a click sends a ripple through them. Draws one still frame when [animate] is false (reduced motion).
 */
@Composable
fun ModuleFieldBackground(
    pointer: PointerTracker,
    background: Color,
    dark: Boolean,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val field = remember { ModuleField() }
    val frame = remember { mutableLongStateOf(0L) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = -1L
        while (isActive) {
            withFrameNanos { now ->
                val dt = if (last < 0) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                field.step(dt, pointer)
                frame.longValue = now
            }
        }
    }
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                frame.longValue // redraw every frame without recomposing
                drawRect(background)
                with(field) { draw(pointer, dark) }
            },
    )
}

private class Node(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val depth: Float,
    var rotation: Float,
    val spin: Float,
    val square: Boolean,
) {
    var offsetX = 0f
    var offsetY = 0f
    var glow = 0f
}

private class ModuleField {
    private val random = Random(seed = 42)
    private var nodes: List<Node> = emptyList()
    private var grid: List<Offset> = emptyList()
    private var width = 0f
    private var height = 0f
    private var unit = 1f
    private var time = 0f
    private var parallaxX = 0f
    private var parallaxY = 0f
    private var screenX = FloatArray(0)
    private var screenY = FloatArray(0)

    private fun layout(size: Size, density: Float) {
        if (size.width == width && size.height == height) return
        val oldWidth = width
        val oldHeight = height
        width = size.width
        height = size.height
        unit = density
        val wanted = ((width * height) / (26_000f * density * density)).toInt().coerceIn(10, 70)
        nodes = if (nodes.isEmpty() || oldWidth == 0f) {
            List(wanted) { newNode() }
        } else {
            nodes.forEach { node ->
                node.x *= width / oldWidth
                node.y *= height / oldHeight
            }
            (nodes + List(max(0, wanted - nodes.size)) { newNode() }).take(wanted)
        }
        screenX = FloatArray(nodes.size)
        screenY = FloatArray(nodes.size)
        val spacing = 30f * density
        grid = buildList {
            var y = spacing / 2
            while (y < height + spacing) {
                var x = spacing / 2
                while (x < width + spacing) {
                    add(Offset(x, y))
                    x += spacing
                }
                y += spacing
            }
        }
    }

    private fun newNode(): Node {
        val angle = random.nextFloat() * 2f * PI.toFloat()
        val speed = (6f + random.nextFloat() * 14f) * unit
        return Node(
            x = random.nextFloat() * width,
            y = random.nextFloat() * height,
            vx = cos(angle) * speed,
            vy = sin(angle) * speed,
            size = (9f + random.nextFloat() * 13f) * unit,
            depth = 0.35f + random.nextFloat() * 0.65f,
            rotation = random.nextFloat() * 90f,
            spin = (random.nextFloat() - 0.5f) * 16f,
            square = random.nextFloat() < 0.7f,
        )
    }

    fun step(dt: Float, pointer: PointerTracker) {
        if (width == 0f) return
        time += dt
        val ease = min(1f, dt * 3f)
        val hasPointer = pointer.position.isSpecified
        val targetX = if (hasPointer) (pointer.position.x / width - 0.5f) else 0f
        val targetY = if (hasPointer) (pointer.position.y / height - 0.5f) else 0f
        parallaxX += (targetX - parallaxX) * ease
        parallaxY += (targetY - parallaxY) * ease

        val iterator = pointer.ripples.iterator()
        while (iterator.hasNext()) {
            val ripple = iterator.next()
            ripple.age += dt
            if (ripple.age > RIPPLE_LIFE) iterator.remove()
        }

        val reach = 180f * unit
        val margin = 40f * unit
        val follow = min(1f, dt * 7f)
        nodes.forEach { node ->
            node.x += node.vx * dt * node.depth
            node.y += node.vy * dt * node.depth
            if (node.x < -margin) node.x += width + 2 * margin
            if (node.x > width + margin) node.x -= width + 2 * margin
            if (node.y < -margin) node.y += height + 2 * margin
            if (node.y > height + margin) node.y -= height + 2 * margin
            node.rotation += node.spin * dt

            val sx = node.x - parallaxX * 40f * unit * node.depth
            val sy = node.y - parallaxY * 40f * unit * node.depth
            var pushX = 0f
            var pushY = 0f
            var glow = 0f
            if (hasPointer) {
                val dx = sx - pointer.position.x
                val dy = sy - pointer.position.y
                val distance = sqrt(dx * dx + dy * dy)
                if (distance < reach && distance > 0.5f) {
                    val strength = 1f - distance / reach
                    val push = strength * strength * 56f * unit * node.depth
                    pushX += dx / distance * push
                    pushY += dy / distance * push
                    glow = strength
                }
            }
            pointer.ripples.forEach { ripple ->
                val dx = sx - ripple.center.x
                val dy = sy - ripple.center.y
                val distance = sqrt(dx * dx + dy * dy)
                val radius = ripple.age * RIPPLE_SPEED * unit
                val band = 56f * unit
                val gap = abs(distance - radius)
                if (gap < band && distance > 0.5f) {
                    val strength = (1f - gap / band) * (1f - ripple.age / RIPPLE_LIFE)
                    pushX += dx / distance * strength * 40f * unit
                    pushY += dy / distance * strength * 40f * unit
                    glow = max(glow, strength)
                }
            }
            node.offsetX += (pushX - node.offsetX) * follow
            node.offsetY += (pushY - node.offsetY) * follow
            node.glow += (glow - node.glow) * min(1f, dt * 6f)
        }
    }

    fun DrawScope.draw(pointer: PointerTracker, dark: Boolean) {
        layout(size, density)
        val strength = if (dark) 1f else 1.35f

        // Soft brand light that drifts slowly and leans away from the pointer.
        val glows = listOf(Brand.Indigo, Brand.Cyan, Brand.Violet)
        glows.forEachIndexed { index, color ->
            val phase = time * (0.05f + index * 0.017f) + index * 2.1f
            val center = Offset(
                x = width * (0.5f + 0.38f * sin(phase)) - parallaxX * 70f * unit * (index + 1),
                y = height * (0.5f + 0.34f * cos(phase * 1.3f)) - parallaxY * 70f * unit * (index + 1),
            )
            val radius = max(width, height) * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.withAlpha((if (dark) 0.20f else 0.14f)), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        translate(left = -parallaxX * 14f * unit, top = -parallaxY * 14f * unit) {
            drawPoints(
                points = grid,
                pointMode = PointMode.Points,
                color = (if (dark) Color.White else Brand.Indigo).withAlpha(if (dark) 0.06f else 0.08f),
                strokeWidth = 1.8f * unit,
                cap = StrokeCap.Round,
            )
        }

        val hasPointer = pointer.position.isSpecified
        if (hasPointer) {
            val radius = 300f * unit
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Brand.Cyan.withAlpha(0.16f * strength), Brand.Indigo.withAlpha(0.05f), Color.Transparent),
                    center = pointer.position,
                    radius = radius,
                ),
                radius = radius,
                center = pointer.position,
            )
        }

        nodes.forEachIndexed { index, node ->
            screenX[index] = node.x - parallaxX * 40f * unit * node.depth + node.offsetX
            screenY[index] = node.y - parallaxY * 40f * unit * node.depth + node.offsetY
        }

        // Links between nearby modules, like a dependency graph.
        val linkReach = 150f * unit
        val linkReach2 = linkReach * linkReach
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val dx = screenX[i] - screenX[j]
                val dy = screenY[i] - screenY[j]
                val distance2 = dx * dx + dy * dy
                if (distance2 > linkReach2) continue
                val closeness = 1f - sqrt(distance2) / linkReach
                val lit = max(nodes[i].glow, nodes[j].glow)
                val alpha = (closeness * 0.20f * min(nodes[i].depth, nodes[j].depth) + lit * closeness * 0.35f) * strength
                drawLine(
                    color = brandAt(screenX[i] / width).withAlpha(alpha),
                    start = Offset(screenX[i], screenY[i]),
                    end = Offset(screenX[j], screenY[j]),
                    strokeWidth = (1f + lit) * unit,
                )
            }
        }

        // Links from the pointer to the modules it's near.
        if (hasPointer) {
            val reach = 200f * unit
            nodes.forEachIndexed { index, _ ->
                val dx = screenX[index] - pointer.position.x
                val dy = screenY[index] - pointer.position.y
                val distance = sqrt(dx * dx + dy * dy)
                if (distance < reach) {
                    drawLine(
                        color = brandAt(screenX[index] / width).withAlpha((1f - distance / reach) * 0.45f * strength),
                        start = pointer.position,
                        end = Offset(screenX[index], screenY[index]),
                        strokeWidth = 1.2f * unit,
                    )
                }
            }
        }

        nodes.forEachIndexed { index, node ->
            val center = Offset(screenX[index], screenY[index])
            val color = brandAt(center.x / width)
            val size = node.size * (1f + 0.4f * node.glow)
            val fillAlpha = (0.06f + 0.22f * node.glow) * strength
            val strokeAlpha = ((0.22f + 0.5f * node.glow) * node.depth + 0.05f) * strength
            if (node.square) {
                rotate(degrees = node.rotation, pivot = center) {
                    val topLeft = Offset(center.x - size / 2, center.y - size / 2)
                    val corner = CornerRadius(size * 0.28f)
                    drawRoundRect(color = color.withAlpha(fillAlpha), topLeft = topLeft, size = Size(size, size), cornerRadius = corner)
                    drawRoundRect(
                        color = color.withAlpha(strokeAlpha),
                        topLeft = topLeft,
                        size = Size(size, size),
                        cornerRadius = corner,
                        style = Stroke(width = 1.4f * unit),
                    )
                    drawCircle(color = color.withAlpha(strokeAlpha), radius = size * 0.12f, center = center)
                }
            } else {
                drawCircle(color = color.withAlpha(fillAlpha), radius = size * 0.42f, center = center)
                drawCircle(color = color.withAlpha(strokeAlpha), radius = size * 0.42f, center = center, style = Stroke(width = 1.4f * unit))
            }
        }

        pointer.ripples.forEach { ripple ->
            val progress = ripple.age / RIPPLE_LIFE
            drawCircle(
                color = Brand.Cyan.withAlpha((1f - progress) * 0.35f * strength),
                radius = ripple.age * RIPPLE_SPEED * unit,
                center = ripple.center,
                style = Stroke(width = (2.5f - 1.5f * progress) * unit),
            )
        }
    }

    /** Cyan on the left, indigo in the middle, violet on the right: the logo's gradient across the page. */
    private fun brandAt(fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        return if (t < 0.5f) lerp(Brand.Cyan, Brand.Indigo, t * 2f) else lerp(Brand.Indigo, Brand.Violet, (t - 0.5f) * 2f)
    }

    private companion object {
        const val RIPPLE_LIFE = 1.4f
        const val RIPPLE_SPEED = 560f
    }
}

private fun Color.withAlpha(alpha: Float): Color = copy(alpha = alpha.coerceIn(0f, 1f))
