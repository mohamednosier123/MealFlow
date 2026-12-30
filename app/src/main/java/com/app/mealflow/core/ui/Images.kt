package com.app.mealflow.core.ui

import com.app.mealflow.BuildConfig

/**
 * The server sends image paths, not full addresses ("/api/v1/images/…"). An image loader cannot fetch a path on its
 * own, so every path is resolved against the server the app is talking to before it is handed to Coil.
 */
object ImageBase {
    /** Set once the session is known (login or a restored session); falls back to the build's server. */
    @Volatile
    var base: String = ""

    fun current(): String = base.trim().ifBlank { BuildConfig.API_BASE_URL }.trimEnd('/')
}

/** An absolute address for an image the server named, or null when there is no image at all. */
fun absoluteImageUrl(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    if (value.startsWith("http://", true) || value.startsWith("https://", true)) return value
    val base = ImageBase.current()
    if (base.isEmpty()) return value
    return if (value.startsWith("/")) base + value else "$base/$value"
}

/**
 * The image loader the app and the screen renders share: the default Coil loader plus the one step that makes the
 * server's relative photo paths load.
 */
fun imageLoader(context: android.content.Context): coil.ImageLoader = coil.ImageLoader.Builder(context)
    .components {
        add(object : coil.map.Mapper<String, String> {
            override fun map(data: String, options: coil.request.Options): String? = absoluteImageUrl(data)
        })
    }
    .crossfade(true)
    .build()
