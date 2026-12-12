package com.kmpstarter.generator_web.platform

/** Short UI sounds. The browser synthesizes them; they stay quiet and under a quarter second. */
enum class Sfx { TAP, SELECT, DESELECT, NEXT, BACK, ERROR, SUCCESS }

/** What the generator needs from the browser. [NoopWebPlatform] stands in everywhere else (tests, previews). */
interface WebPlatform {
    /** The user asked the OS for less motion: animations should snap. */
    val prefersReducedMotion: Boolean

    fun play(sfx: Sfx)

    fun loadPreference(key: String): String?

    /** Stores [value] under [key]; null removes it. */
    fun savePreference(key: String, value: String?)

    /** Hands [bytes] to the browser as a file download. */
    fun download(fileName: String, bytes: ByteArray)

    fun openUrl(url: String)

    fun copyToClipboard(text: String)
}

object NoopWebPlatform : WebPlatform {
    private val preferences = mutableMapOf<String, String>()
    override val prefersReducedMotion: Boolean = false
    override fun play(sfx: Sfx) = Unit
    override fun loadPreference(key: String): String? = preferences[key]
    override fun savePreference(key: String, value: String?) {
        if (value == null) preferences.remove(key) else preferences[key] = value
    }
    override fun download(fileName: String, bytes: ByteArray) = Unit
    override fun openUrl(url: String) = Unit
    override fun copyToClipboard(text: String) = Unit
}
