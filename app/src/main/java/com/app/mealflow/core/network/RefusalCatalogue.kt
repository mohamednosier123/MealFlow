package com.app.mealflow.core.network

/**
 * The sentences the server can say about a refusal, fetched once after sign-in and kept in memory.
 *
 * <p>The app carries its own copy for the codes it knows, because a phone that cannot reach the server still has to say
 * why it cannot reach the server. This is what covers a code the server learned after this build shipped: without it a
 * new refusal would reach the screen as the polite generic sentence, which is honest but says nothing.
 */
object RefusalCatalogue {

    @Volatile
    private var messages: Map<String, String> = emptyMap()

    fun replace(fetched: Map<String, String>) {
        messages = fetched
    }

    /** The server's own sentence for a code, or null when neither this build nor the catalogue knows it. */
    fun of(code: String): String? = messages[code.trim().uppercase()]?.takeIf { it.isNotBlank() }
}
