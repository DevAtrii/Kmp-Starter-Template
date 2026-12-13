package com.kmpstarter.generator_web.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmpstarter.generator_web.platform.Sfx
import com.kmpstarter.generator_web.platform.WebPlatform
import com.kmpstarter.generator_web.resources.Res
import com.kmpstarter.generator_web.resources.starter_logo
import com.kmpstarter.generator_web.ui.theme.Brand
import com.kmpstarter.generator_web.ui.theme.LocalReducedMotion
import com.kmpstarter.generator_web.ui.theme.motion
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.painterResource

const val DOCS_URL = "https://starter.atherio.dev/"
const val CLI_DOCS_URL = "https://starter.atherio.dev/getting-started/"
const val ISSUES_URL = "https://github.com/DevAtrii/Kmp-Starter-Template/issues/new"

/** Sound and theme choices, remembered in the browser. */
@Stable
class AppSettings(private val platform: WebPlatform) {

    var muted: Boolean by mutableStateOf(platform.loadPreference(KEY_MUTED) == "true")
        private set

    /** null follows the system theme. */
    var darkOverride: Boolean? by mutableStateOf(
        when (platform.loadPreference(KEY_THEME)) {
            "dark" -> true
            "light" -> false
            else -> null
        },
    )
        private set

    fun play(sfx: Sfx) {
        if (!muted) platform.play(sfx)
    }

    fun toggleMuted() {
        muted = !muted
        platform.savePreference(KEY_MUTED, muted.toString())
        play(Sfx.TAP)
    }

    fun setDark(dark: Boolean) {
        darkOverride = dark
        platform.savePreference(KEY_THEME, if (dark) "dark" else "light")
        play(Sfx.TAP)
    }

    private companion object {
        const val KEY_MUTED = "starter.generator.muted"
        const val KEY_THEME = "starter.generator.theme"
    }
}

val LocalAppSettings = staticCompositionLocalOf<AppSettings> { error("AppSettings not provided") }

@Composable
fun TopBar(
    dark: Boolean,
    compact: Boolean,
    onOpenDocs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalAppSettings.current
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = if (compact) 8.dp else 24.dp, vertical = if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 12.dp),
    ) {
        FloatingLogo(size = if (compact) 38.dp else 44.dp)
        Row(
            modifier = Modifier.weight(1f).padding(start = if (compact) 6.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (compact) "Starter" else "KMP Starter Generator",
                style = (if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                    .copy(brush = Brush.linearGradient(listOf(Brand.Indigo, Brand.Violet))),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Pill(
                text = "ALPHA",
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        if (compact) {
            IconButton(onClick = onOpenDocs) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = "Docs")
            }
        } else {
            TextButton(onClick = onOpenDocs) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Docs", modifier = Modifier.padding(start = 8.dp))
            }
        }
        IconButton(onClick = settings::toggleMuted) {
            Crossfaded(settings.muted) { muted ->
                Icon(
                    imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (muted) "Turn sounds on" else "Mute sounds",
                )
            }
        }
        IconButton(onClick = { settings.setDark(!dark) }) {
            Crossfaded(dark) { isDark ->
                Icon(
                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDark) "Light theme" else "Dark theme",
                )
            }
        }
    }
}

/** Swaps an icon with a little pop. */
@Composable
private fun <T> Crossfaded(state: T, content: @Composable (T) -> Unit) {
    val enter = motion(tween<Float>(220))
    AnimatedContent(
        targetState = state,
        transitionSpec = { (fadeIn(enter) + scaleIn(enter, initialScale = 0.6f)) togetherWith (fadeOut(enter) + scaleOut(enter, targetScale = 0.6f)) },
        label = "iconSwap",
    ) { value -> content(value) }
}

/** The KMP Starter logo, bobbing gently (still under reduced motion). */
@Composable
fun FloatingLogo(size: Dp, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val transition = rememberInfiniteTransition(label = "logo")
    val lift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "logoLift",
    )
    val t = if (reduced) 0f else lift
    Image(
        painter = painterResource(Res.drawable.starter_logo),
        contentDescription = "KMP Starter logo",
        modifier = modifier.size(size).graphicsLayer {
            translationY = -3.dp.toPx() * t
            rotationZ = -4f + 8f * t
        },
    )
}
