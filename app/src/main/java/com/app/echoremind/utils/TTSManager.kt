package com.example.echoremind.utils

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.echoremind.data.Task
import java.util.*

class TTSManager(context: Context, private val onInitialized: () -> Unit) {

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                isInitialized = true
                onInitialized()
            }
        }
    }

    fun readTasks(tasks: List<Task>) {
        if (!isInitialized || tasks.isEmpty()) return

        val incompleteTasks = tasks.filter { !it.isCompleted }
        if (incompleteTasks.isEmpty()) return

        val text = incompleteTasks.mapIndexed { index, task ->
            "Task ${index + 1}: ${task.title}"
        }.joinToString(". ")

        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}