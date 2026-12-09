package com.rojascorp.atlasmobile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class AtlasVoiceAssistant(
    private val context: Context,
    private val onStatus: (String) -> Unit,
    private val onCommandReady: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context, this)
    private var recognizer: SpeechRecognizer? = null
    private var waitingForOrder = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("es", "VE")
            tts?.setSpeechRate(1.08f)
        }
    }

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "atlas_utt")
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStatus("Reconocimiento de voz no disponible en este dispositivo.")
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onStatus(if (waitingForOrder) "Escuchando tu orden..." else "Di 'ATLAS' para activarme...")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    onStatus("Micrófono en espera (toca para hablar).")
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase()?.trim() ?: ""
                    if (text.isEmpty()) return

                    if (!waitingForOrder && text.contains("atlas")) {
                        val afterWake = text.substringAfter("atlas").trim()
                        if (afterWake.length >= 4) {
                            onCommandReady(afterWake)
                        } else {
                            waitingForOrder = true
                            speak("Sí, dígame.")
                            onStatus("ATLAS: Sí, dígame...")
                        }
                    } else if (waitingForOrder) {
                        waitingForOrder = false
                        onCommandReady(text)
                    } else {
                        onCommandReady(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-VE")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer?.startListening(intent)
    }

    fun shutdown() {
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
    }
}
