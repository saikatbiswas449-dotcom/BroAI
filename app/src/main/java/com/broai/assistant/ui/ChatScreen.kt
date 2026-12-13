package com.broai.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.broai.assistant.ai.GeminiClient
import com.broai.assistant.data.ApiKeyStore
import com.broai.assistant.voice.VoiceEngine
import kotlinx.coroutines.launch

@Composable
fun ChatScreen() {

    val context = LocalContext.current

    val keyStore = remember {
        ApiKeyStore(context.applicationContext)
    }

    val voiceEngine = remember {
        VoiceEngine(context.applicationContext)
    }

    DisposableEffect(voiceEngine) {
        onDispose {
            voiceEngine.release()
        }
    }

    val gemini = remember { GeminiClient() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val voicePrefs = remember {
        context.getSharedPreferences(
            "bro_voice_settings", 0
        )
    }

    var selectedVoice by remember {
        mutableStateOf(
            voicePrefs.getString("voice", "MAYA")
                ?: "MAYA"
        )
    }

    var voiceEnabled by remember {
        mutableStateOf(
            voicePrefs.getBoolean("enabled", true)
        )
    }

    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf(
            "Hello Boss! আমি Bro AI।"
        )
    }

    LaunchedEffect(selectedVoice) {
        voiceEngine.setVoice(selectedVoice)

        voicePrefs.edit()
            .putString("voice", selectedVoice)
            .apply()
    }

    LaunchedEffect(voiceEnabled) {
        voicePrefs.edit()
            .putBoolean("enabled", voiceEnabled)
            .apply()

        if (!voiceEnabled) {
            voiceEngine.stop()
        }
    }

    if (showSettings) {
        SettingsScreen(
            onBack = { showSettings = false }
        )
        return
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(
                messages.lastIndex
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "BRO AI",
                    color = Color(0xFF00E5FF),
                    fontSize = 30.sp
                )

                Text(
                    text = "Your Personal AI Assistant",
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }

            IconButton(
                onClick = {
                    voiceEngine.stop()
                    showSettings = true
                }
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color(0xFF00E5FF)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1F2937)
            )
        ) {

            Column(
                modifier = Modifier.padding(12.dp)
            ) {

                Text(
                    text = "AI Voice",
                    color = Color(0xFF00E5FF),
                    fontSize = 16.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    FilterChip(
                        selected = selectedVoice == "MAYA",
                        onClick = {
                            voiceEngine.stop()
                            selectedVoice = "MAYA"
                        },
                        label = { Text("MAYA") }
                    )

                    FilterChip(
                        selected = selectedVoice == "BRO",
                        onClick = {
                            voiceEngine.stop()
                            selectedVoice = "BRO"
                        },
                        label = { Text("BRO") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(
                        text = "Voice Reply",
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )

                    Switch(
                        checked = voiceEnabled,
                        onCheckedChange = {
                            voiceEnabled = it
                        }
                    )
                }

                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    TextButton(
                        onClick = {
                            voiceEngine.setVoice(
                                selectedVoice
                            )

                            voiceEngine.speak(
                                "হ্যালো Boss, আমি $selectedVoice। তুমি কেমন আছো?"
                            )
                        }
                    ) {
                        Text("Test Voice")
                    }

                    TextButton(
                        onClick = {
                            voiceEngine.stop()
                        }
                    ) {
                        Text("Stop")
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {
            items(messages) { message ->

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor =
                            if (message.startsWith("You:"))
                                Color(0xFF163746)
                            else
                                Color(0xFF1F2937)
                    )
                ) {
                    Text(
                        text = message,
                        color = Color.White,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        if (isLoading) {
            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color(0xFF00E5FF),
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(10.dp))

                Text(
                    text = "Bro AI is thinking...",
                    color = Color(0xFF00E5FF)
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            IconButton(
                onClick = {
                    messages.add(
                        "Bro AI: Microphone setup pending"
                    )
                }
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Microphone",
                    tint = Color(0xFF00E5FF)
                )
            }

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("Ask Bro AI...")
                }
            )

            IconButton(
                enabled = !isLoading,
                onClick = {

                    val question = input.trim()

                    if (question.isNotEmpty()) {

                        if (!keyStore.hasApiKey()) {
                            showSettings = true
                        } else {

                            voiceEngine.stop()

                            messages.add("You: $question")
                            input = ""
                            isLoading = true

                            scope.launch {
                                try {

                                    val answer = gemini.ask(
                                        keyStore.getApiKey(),
                                        question
                                    )

                                    messages.add(
                                        "Bro AI: $answer"
                                    )

                                    if (voiceEnabled &&
                                        !showSettings
                                    ) {
                                        voiceEngine.setVoice(
                                            selectedVoice
                                        )

                                        voiceEngine.speak(
                                            answer
                                        )
                                    }

                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    }
                }
            ) {
                Icon(
                    Icons.Default.Send,
                    contentDescription = "Send",
                    tint = Color(0xFF00E5FF)
                )
            }
        }
    }
}
