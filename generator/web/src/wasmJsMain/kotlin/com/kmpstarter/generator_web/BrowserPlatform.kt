@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.kmpstarter.generator_web

import com.kmpstarter.generator_web.platform.Sfx
import com.kmpstarter.generator_web.platform.WebPlatform

/** [WebPlatform] on top of browser APIs: Web Audio, localStorage, Blob downloads and the clipboard. */
class BrowserPlatform : WebPlatform {

    override val prefersReducedMotion: Boolean = prefersReducedMotionJs()

    override fun play(sfx: Sfx) {
        // Short synthesized blips, quiet on purpose: (wave, start Hz, end Hz, seconds, gain, delay).
        when (sfx) {
            Sfx.TAP -> tone("sine", 880.0, 700.0, 0.05, 0.035, 0.0)
            Sfx.SELECT -> tone("sine", 660.0, 990.0, 0.08, 0.045, 0.0)
            Sfx.DESELECT -> tone("sine", 600.0, 420.0, 0.08, 0.035, 0.0)
            Sfx.NEXT -> {
                tone("triangle", 523.25, 523.25, 0.07, 0.05, 0.0)
                tone("triangle", 783.99, 783.99, 0.09, 0.05, 0.06)
            }
            Sfx.BACK -> {
                tone("triangle", 659.25, 659.25, 0.07, 0.045, 0.0)
                tone("triangle", 493.88, 493.88, 0.09, 0.045, 0.06)
            }
            Sfx.ERROR -> {
                tone("triangle", 233.0, 200.0, 0.09, 0.06, 0.0)
                tone("triangle", 196.0, 165.0, 0.14, 0.06, 0.09)
            }
            Sfx.SUCCESS -> listOf(523.25, 659.25, 783.99, 1046.5).forEachIndexed { index, frequency ->
                tone("sine", frequency, frequency, 0.22, 0.045, index * 0.075)
            }
        }
    }

    override fun loadPreference(key: String): String? = loadPreferenceJs(key)

    override fun savePreference(key: String, value: String?) = savePreferenceJs(key, value)

    override fun download(fileName: String, bytes: ByteArray) {
        // Packs 4 bytes per call into an Int32Array view: far fewer Wasm-to-JS calls for a multi-MB zip.
        val padded = (bytes.size + 3) / 4 * 4
        val buffer = newBuffer(padded)
        val words = int32View(buffer)
        var index = 0
        while (index < bytes.size) {
            val b0 = bytes[index].toInt() and 0xFF
            val b1 = bytes.getOrElse(index + 1) { 0 }.toInt() and 0xFF
            val b2 = bytes.getOrElse(index + 2) { 0 }.toInt() and 0xFF
            val b3 = bytes.getOrElse(index + 3) { 0 }.toInt() and 0xFF
            setWord(words, index / 4, b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24))
            index += 4
        }
        downloadBlob(buffer, bytes.size, fileName)
    }

    override fun openUrl(url: String) = openUrlJs(url)

    override fun copyToClipboard(text: String) = copyJs(text)
}

/** `?demo` in the page URL: walk through the UI without fetching the starter source. */
fun isDemoMode(): Boolean = isDemoModeJs()

fun removeSplash(): Unit = js("{ const s = document.getElementById('splash'); if (s) s.remove(); }")

private fun isDemoModeJs(): Boolean = js("new URLSearchParams(window.location.search).has('demo')")

private fun prefersReducedMotionJs(): Boolean =
    js("!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)")

private fun tone(type: String, from: Double, to: Double, seconds: Double, gain: Double, delay: Double): Unit = js(
    """{
    try {
        const C = window.AudioContext || window.webkitAudioContext;
        if (!C) return;
        if (!window.__starterAudio) window.__starterAudio = new C();
        const ctx = window.__starterAudio;
        if (ctx.state === 'suspended') ctx.resume();
        const start = ctx.currentTime + delay;
        const osc = ctx.createOscillator();
        const amp = ctx.createGain();
        osc.type = type;
        osc.frequency.setValueAtTime(from, start);
        osc.frequency.exponentialRampToValueAtTime(to, start + seconds);
        amp.gain.setValueAtTime(0.0001, start);
        amp.gain.exponentialRampToValueAtTime(gain, start + 0.012);
        amp.gain.exponentialRampToValueAtTime(0.0001, start + seconds);
        osc.connect(amp);
        amp.connect(ctx.destination);
        osc.start(start);
        osc.stop(start + seconds + 0.03);
    } catch (e) {}
}"""
)

private fun loadPreferenceJs(key: String): String? =
    js("(function () { try { return window.localStorage.getItem(key); } catch (e) { return null; } })()")

private fun savePreferenceJs(key: String, value: String?): Unit = js(
    """{
    try {
        if (value === null || value === undefined) window.localStorage.removeItem(key);
        else window.localStorage.setItem(key, value);
    } catch (e) {}
}"""
)

private fun newBuffer(size: Int): JsAny = js("new ArrayBuffer(size)")

private fun int32View(buffer: JsAny): JsAny = js("new Int32Array(buffer)")

private fun setWord(words: JsAny, index: Int, value: Int): Unit = js("{ words[index] = value; }")

private fun downloadBlob(buffer: JsAny, length: Int, fileName: String): Unit = js(
    """{
    const blob = new Blob([new Uint8Array(buffer, 0, length)], { type: 'application/zip' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = fileName;
    link.rel = 'noopener';
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(function () { URL.revokeObjectURL(url); }, 30000);
}"""
)

private fun openUrlJs(url: String): Unit = js("{ window.open(url, '_blank', 'noopener'); }")

private fun copyJs(text: String): Unit =
    js("{ if (navigator.clipboard) navigator.clipboard.writeText(text).catch(function () {}); }")
