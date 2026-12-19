package com.app.mealflow.core.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.app.mealflow.R
import java.util.Locale

/**
 * What the screen needs to offer voice input. [mode] is 0 = Arabic and English automatically, 1 = Arabic only, 2 = English only.
 */
class VoiceController(
    val listening: Boolean,
    val partial: String,
    val mode: Int,
    val start: () -> Unit,
    val stop: () -> Unit,
    val cycleMode: () -> Unit,
)

private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12   // Android 12+
private const val ERROR_LANGUAGE_UNAVAILABLE = 13     // Android 12+

/**
 * Voice input that works in Arabic and English. It listens inside the app (microphone permission), shows what it hears while you speak,
 * and when one language is not understood ("no match", "language unavailable") it automatically tries the other one.
 */
@Composable
fun rememberVoiceInput(onResult: (String) -> Unit): VoiceController {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onResult)
    var listening by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    val noMatch = stringResource(R.string.voice_no_match)
    val micError = stringResource(R.string.voice_mic_error)
    val network = stringResource(R.string.voice_network)
    val permissionText = stringResource(R.string.voice_permission)
    val unavailable = stringResource(R.string.voice_unavailable)
    val busy = stringResource(R.string.voice_busy)
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    fun languages(): List<String> {
        val appArabic = AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("ar") || Locale.getDefault().language == "ar"
        return when (mode) {
            1 -> listOf("ar-EG", "ar-SA")
            2 -> listOf("en-US", "en-GB")
            else -> if (appArabic) listOf("ar-EG", "en-US") else listOf("en-US", "ar-EG")
        }
    }

    fun listen(index: Int) {
        val languages = languages()
        recognizer?.destroy()
        val engine = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = engine

        fun fail(code: Int) {
            val tryNext = code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                code == ERROR_LANGUAGE_NOT_SUPPORTED || code == ERROR_LANGUAGE_UNAVAILABLE
            if (tryNext && index + 1 < languages.size) {
                // not understood in this language: listen again in the other one (posted, because the old recogniser is still inside its own callback)
                android.os.Handler(android.os.Looper.getMainLooper()).post { listen(index + 1) }
                return
            }
            listening = false
            partial = ""
            say(
                when (code) {
                    SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_CLIENT -> micError
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> permissionText
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> network
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> busy
                    else -> noMatch
                },
            )
        }

        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) = fail(error)

            override fun onPartialResults(partialResults: Bundle?) {
                partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            }

            override fun onResults(results: Bundle?) {
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (heard.isBlank()) { fail(SpeechRecognizer.ERROR_NO_MATCH); return }
                listening = false
                partial = ""
                latest(heard)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languages[index])
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languages[index])
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)   // do not cut people off early
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }
        engine.startListening(intent)
    }

    fun begin() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) { say(unavailable); return }
        partial = ""
        listening = true
        listen(0)
    }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else say(permissionText)
    }

    DisposableEffect(Unit) { onDispose { recognizer?.destroy(); recognizer = null } }

    return VoiceController(
        listening = listening,
        partial = partial,
        mode = mode,
        start = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin()
            else askPermission.launch(Manifest.permission.RECORD_AUDIO)
        },
        stop = { recognizer?.stopListening(); listening = false },
        cycleMode = { mode = (mode + 1) % 3 },
    )
}

/** Short label for the language button. */
@Composable
fun VoiceController.modeLabel(): String = stringResource(
    when (mode) {
        1 -> R.string.voice_lang_ar
        2 -> R.string.voice_lang_en
        else -> R.string.voice_lang_auto
    },
)
