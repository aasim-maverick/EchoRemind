package com.example.echoremind

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.echoremind.data.AppDatabase
import com.example.echoremind.data.TaskRepository
import com.example.echoremind.ui.MainScreen
import com.example.echoremind.ui.VoiceInputSheet
import com.example.echoremind.utils.TTSManager
import com.example.echoremind.utils.VoiceManager
import com.example.echoremind.viewmodel.TaskViewModel
import android.util.Log

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: TaskViewModel
    private lateinit var voiceManager: VoiceManager
    private lateinit var ttsManager: TTSManager

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Permission granted - the voice input will be triggered from the Composable
        } else {
            Toast.makeText(this, "Microphone permission required for voice input", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = AppDatabase.getDatabase(this)
        val repository = TaskRepository(database.taskDao())

        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return TaskViewModel(repository) as T
            }
        })[TaskViewModel::class.java]

        voiceManager = VoiceManager(this)
        ttsManager = TTSManager(this) {
            // TTS initialized
        }

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EchoRemindApp()
                }
            }
        }
    }

    @Composable
    private fun EchoRemindApp() {
        var showVoiceSheet by remember { mutableStateOf(false) }
        var transcribedText by remember { mutableStateOf("") }
        var isListening by remember { mutableStateOf(false) }
        val tasks by viewModel.tasks.collectAsState(initial = emptyList())

        // Check if speech recognition is available
        LaunchedEffect(Unit) {
            if (!voiceManager.isAvailable()) {
                Toast.makeText(
                    this@MainActivity,
                    "Speech recognition not available on this device",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        MainScreen(
            viewModel = viewModel,
            onRequestVoiceInput = {
                if (checkPermission()) {
                    if (!voiceManager.isAvailable()) {
                        Toast.makeText(
                            this@MainActivity,
                            "Speech recognition not available. Please type your task.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    showVoiceSheet = true
                    transcribedText = ""
                    isListening = true
                    startVoiceInput { result ->
                        transcribedText = result
                        isListening = false
                    }
                } else {
                    requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onReadTasks = {
                val incomplete = tasks.filter { !it.isCompleted }
                if (incomplete.isEmpty()) {
                    Toast.makeText(
                        this@MainActivity,
                        "No incomplete tasks to read",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Reading ${incomplete.size} task(s)",
                        Toast.LENGTH_SHORT
                    ).show()
                    ttsManager.readTasks(tasks)
                }
            }
        )

        if (showVoiceSheet) {
            VoiceInputSheet(
                transcribedText = transcribedText,
                isListening = isListening,
                onSave = {
                    viewModel.addTask(transcribedText)
                    showVoiceSheet = false
                    voiceManager.stopListening()
                    isListening = false
                    transcribedText = ""
                },
                onCancel = {
                    showVoiceSheet = false
                    voiceManager.stopListening()
                    isListening = false
                    transcribedText = ""
                },
                onTextChange = { transcribedText = it }
            )
        }
    }

    private fun startVoiceInput(onResult: (String) -> Unit) {
        Log.d("MainActivity", "startVoiceInput called")
        Log.d("MainActivity", "Speech recognition available: ${voiceManager.isAvailable()}")
        Log.d("MainActivity", "Permission granted: ${checkPermission()}")

        try {
            voiceManager.startListening(
                onResult = { result ->
                    Log.d("MainActivity", "Got result: $result")
                    onResult(result)
                },
                onError = { errorMsg ->
                    Log.e("MainActivity", "Voice error: $errorMsg")
                    Toast.makeText(this, "Voice Error: $errorMsg", Toast.LENGTH_LONG).show()
                }
            )
        } catch (e: Exception) {
            Log.e("MainActivity", "Exception in startVoiceInput", e)
            Toast.makeText(this, "Exception: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun checkPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        super.onDestroy()
        voiceManager.stopListening()
        ttsManager.shutdown()
    }
}