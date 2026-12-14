
package com.broai.assistant.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.broai.assistant.voice.SpeechEngine
import com.broai.assistant.voice.BackgroundVoiceService
import com.broai.assistant.control.PhoneControlEngine
import com.broai.assistant.accessibility.BroAccessibilityService
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import java.util.Locale

@Composable
fun ChatScreen() {
    val context = LocalContext.current
    val keyStore = remember { ApiKeyStore(context.applicationContext) }
    val voiceEngine = remember { VoiceEngine(context.applicationContext) }
    val speechEngine = remember { SpeechEngine(context) }
    val phoneControl = remember { PhoneControlEngine(context) }
    val gemini = remember { GeminiClient() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val prefs = remember {
        context.getSharedPreferences("bro_voice_settings", 0)
    }

    val cyan = Color(0xFF00E5FF)
    val green = Color(0xFF4ADE80)
    val cardColor = Color(0xFF1F2937)

    var selectedVoice by remember {
        mutableStateOf(prefs.getString("voice", "MAYA") ?: "MAYA")
    }
    var language by remember {
        mutableStateOf(prefs.getString("language", "bn-IN") ?: "bn-IN")
    }
    var voiceEnabled by remember {
        mutableStateOf(prefs.getBoolean("enabled", true))
    }
    var controlEnabled by remember {
        mutableStateOf(prefs.getBoolean("phone_control", false))
    }
    var accessibilityConnected by remember {
        mutableStateOf(BroAccessibilityService.isConnected())
    }

    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var speechBusy by remember { mutableStateOf(false) }
    var backgroundRequested by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf("Hello Boss! আমি Bro AI।")
    }

    val serviceIntent = remember {
        Intent(context, BackgroundVoiceService::class.java)
    }

    DisposableEffect(voiceEngine, speechEngine) {
        onDispose {
            speechEngine.release()
            voiceEngine.release()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            accessibilityConnected = BroAccessibilityService.isConnected()
            delay(1000)
        }
    }

    LaunchedEffect(selectedVoice) {
        voiceEngine.setVoice(selectedVoice)
        prefs.edit().putString("voice", selectedVoice).apply()
    }

    LaunchedEffect(language) {
        prefs.edit().putString("language", language).apply()
    }

    LaunchedEffect(voiceEnabled) {
        prefs.edit().putBoolean("enabled", voiceEnabled).apply()
        if (!voiceEnabled) voiceEngine.stop()
    }

    LaunchedEffect(controlEnabled) {
        prefs.edit().putBoolean("phone_control", controlEnabled).apply()
    }

// END OF PART 1

    fun stopBackground() {
        context.stopService(serviceIntent)
        backgroundRequested = false
    }

    fun startBackground() {
        if (context.checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        speechEngine.release()
        voiceEngine.stop()
        speechBusy = false
        isListening = false

        try {
            prefs.edit()
                .putString("voice", selectedVoice)
                .putString("language", language)
                .putBoolean("enabled", voiceEnabled)
                .putBoolean("phone_control", controlEnabled)
                .apply()

            context.startForegroundService(serviceIntent)
            backgroundRequested = true
            messages.add("Bro AI: Check Background Voice notification.")
        } catch (e: Exception) {
            backgroundRequested = false
            messages.add("Bro AI: Background Voice চালু হয়নি।")
        }
    }

    val notificationPermission =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) startBackground()
            else messages.add("Bro AI: Notification Permission প্রয়োজন।")
        }

    fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            startBackground()
        }
    }

    val backgroundPermission =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) checkNotificationPermission()
            else messages.add("Bro AI: Microphone Permission প্রয়োজন।")
        }

    fun reply(answer: String) {
        messages.add("Bro AI: $answer")
        if (voiceEnabled && !showSettings) {
            voiceEngine.setVoice(selectedVoice)
            voiceEngine.speak(answer)
        }
    }

    fun openAccessibilitySettings() {
        try {
            context.startActivity(
                Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)
            )
        } catch (e: Exception) {
            reply("Boss, Accessibility Settings খুলতে পারলাম না।")
        }
    }

    fun executeLocalCommand(command: String): String? {
        val text = command.lowercase(Locale.ROOT)
            .trim().trimEnd('.', '।', '!', '?').trim()

        val action = when (text) {
            "হোমে যাও", "হোম স্ক্রিনে যাও",
            "go home", "होम पर जाओ" -> "home"
            "পিছনে যাও", "ব্যাক করো",
            "go back", "वापस जाओ" -> "back"
            "রিসেন্ট অ্যাপ খোলো",
            "open recent apps" -> "recent"
            "নোটিফিকেশন দেখাও",
            "open notifications",
            "show notifications" -> "notifications"
            "নিচে স্ক্রল করো", "scroll down" -> "down"
            "উপরে স্ক্রল করো", "scroll up" -> "up"
            else -> null
        }

        if (action != null) {
            val service = BroAccessibilityService.getInstance()
                ?: return "Boss, Accessibility Permission চালু করো।"

            val success = when (action) {
                "home" -> service.goHome()
                "back" -> service.goBack()
                "recent" -> service.openRecentApps()
                "notifications" -> service.openNotifications()
                "down" -> service.scrollDown()
                "up" -> service.scrollUp()
                else -> false
            }

            return if (success) "ঠিক আছে Boss।"
            else "Boss, কাজটি করতে পারলাম না।"
        }

        val safeCommands = setOf(
            "ইউটিউব খোলো", "ইউটিউব খুলে দাও",
            "youtube খোলো", "open youtube",
            "হোয়াটসঅ্যাপ খোলো", "হোয়াটসঅ্যাপ খুলে দাও",
            "হোয়াটসঅ্যাপ খোলো", "whatsapp খোলো",
            "open whatsapp", "ক্রোম খোলো",
            "chrome খোলো", "open chrome",
            "আওয়াজ বাড়াও", "আওয়াজ বাড়াও",
            "ভলিউম বাড়াও", "ভলিউম বাড়াও",
            "volume up", "increase volume",
            "আওয়াজ কমাও", "আওয়াজ কমাও",
            "ভলিউম কমাও", "volume down",
            "decrease volume", "ব্যাটারি কত",
            "ব্যাটারি কত আছে", "চার্জ কত",
            "চার্জ কত আছে", "battery status",
            "battery percentage", "সেটিংস খোলো",
            "open settings", "यूट्यूब खोलो",
            "क्रोम खोलो", "आवाज बढ़ाओ",
            "आवाज कम करो", "बैटरी कितनी"
        )

        return if (text in safeCommands) {
            phoneControl.execute(text)
        } else null
    }

// END OF PART 2

    fun sendMessage(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isBlank() || isLoading || speechBusy) return

        stopBackground()
        voiceEngine.stop()
        messages.add("You: $question")
        input = ""

        if (controlEnabled) {
            val localAnswer = try {
                executeLocalCommand(question)
            } catch (e: Exception) {
                "Boss, ফোনের কাজটি করতে পারলাম না।"
            }

            if (localAnswer != null) {
                reply(localAnswer)
                return
            }
        }

        if (!keyStore.hasApiKey()) {
            showSettings = true
            return
        }

        isLoading = true

        scope.launch {
            try {
                val answer = gemini.ask(
                    keyStore.getApiKey(), question
                )
                reply(answer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messages.add("Bro AI: উত্তর পাওয়া যায়নি।")
            } finally {
                isLoading = false
            }
        }
    }

    fun startVoice() {
        if (speechBusy || isLoading || showSettings) return

        stopBackground()
        voiceEngine.stop()
        speechBusy = true
        isListening = true

        scope.launch {
            delay(600)
            if (!speechBusy || showSettings) return@launch

            speechEngine.startListening(
                language = language,
                onResult = { text ->
                    speechBusy = false
                    isListening = false
                    input = text
                    sendMessage(text)
                },
                onError = { error ->
                    speechBusy = false
                    isListening = false
                    messages.add("Bro AI: $error")
                },
                onListening = { listening ->
                    isListening = listening
                }
            )
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) startVoice()
            else messages.add("Bro AI: Microphone Permission প্রয়োজন।")
        }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
        return
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size + 2)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("BRO AI", color = cyan, fontSize = 30.sp)
                Text(
                    "Your Personal AI Assistant",
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }

            IconButton(onClick = {
                stopBackground()
                speechEngine.release()
                voiceEngine.stop()
                speechBusy = false
                isListening = false
                showSettings = true
            }) {
                Icon(Icons.Default.Settings, "Settings", tint = cyan)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = cardColor
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("AI Voice", color = cyan)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = language == "bn-IN",
                                onClick = { language = "bn-IN" },
                                enabled = !speechBusy,
                                label = { Text("বাংলা") }
                            )
                            FilterChip(
                                selected = language == "hi-IN",
                                onClick = { language = "hi-IN" },
                                enabled = !speechBusy,
                                label = { Text("हिंदी") }
                            )
                            FilterChip(
                                selected = language == "en-IN",
                                onClick = { language = "en-IN" },
                                enabled = !speechBusy,
                                label = { Text("English") }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Voice Reply",
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = voiceEnabled,
                                onCheckedChange = { voiceEnabled = it }
                            )
                        }

                        Row {
                            TextButton(
                                enabled = !speechBusy && !isLoading,
                                onClick = {
                                    stopBackground()
                                    voiceEngine.setVoice(selectedVoice)
                                    val sample = when (language) {
                                        "hi-IN" -> "नमस्ते बॉस, मैं $selectedVoice हूँ।"
                                        "en-IN" -> "Hello Boss, I am $selectedVoice."
                                        else -> "হ্যালো Boss, আমি $selectedVoice।"
                                    }
                                    voiceEngine.speak(sample)
                                }
                            ) {
                                Text("Test Voice")
                            }

                            TextButton(
                                onClick = { voiceEngine.stop() }
                            ) {
                                Text("Stop")
                            }
                        }
                    }
                }
            }

// END OF PART 3

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = cardColor
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Phone Control",
                                color = cyan,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = controlEnabled,
                                onCheckedChange = {
                                    controlEnabled = it
                                    prefs.edit()
                                        .putBoolean("phone_control", it)
                                        .apply()
                                    if (!it) stopBackground()
                                }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (accessibilityConnected)
                                    "Accessibility Connected"
                                else "Accessibility Off",
                                color = if (accessibilityConnected)
                                    green else Color.Gray,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )

                            TextButton(
                                onClick = { openAccessibilitySettings() }
                            ) {
                                Text("Permission")
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = cardColor
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {

                        Text(
                            "Background Voice",
                            color = cyan,
                            fontSize = 16.sp
                        )

                        Text(
                            if (backgroundRequested)
                                "Start requested - Check notification"
                            else "Start voice service when needed",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = !isLoading &&
                                    !speechBusy && controlEnabled,
                                onClick = {
                                    if (context.checkSelfPermission(
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        checkNotificationPermission()
                                    } else {
                                        backgroundPermission.launch(
                                            Manifest.permission.RECORD_AUDIO
                                        )
                                    }
                                }
                            ) {
                                Text("Start")
                            }

                            OutlinedButton(
                                onClick = {
                                    stopBackground()
                                    messages.add(
                                        "Bro AI: Background Voice Stop requested."
                                    )
                                }
                            ) {
                                Text("Stop")
                            }
                        }

                        Text(
                            "Experimental: Hey Bro / Hey Maya",
                            color = cyan,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            items(messages) { message ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor =
                            if (message.startsWith("You:"))
                                Color(0xFF163746)
                            else cardColor
                    )
                ) {
                    Text(
                        message,
                        color = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (speechBusy || isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = cyan,
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(10.dp))

                Text(
                    when {
                        isListening -> "Listening Boss..."
                        speechBusy -> "Recognizing voice..."
                        else -> "Bro AI is thinking..."
                    },
                    color = cyan
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                enabled = !isLoading,
                onClick = {
                    if (speechBusy) {
                        speechEngine.release()
                        speechBusy = false
                        isListening = false
                    } else {
                        if (context.checkSelfPermission(
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            startVoice()
                        } else {
                            permissionLauncher.launch(
                                Manifest.permission.RECORD_AUDIO
                            )
                        }
                    }
                }
            ) {
                Icon(
                    Icons.Default.Mic,
                    "Microphone",
                    tint = if (speechBusy) Color.Red else cyan
                )
            }

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask Bro AI...") }
            )

            IconButton(
                enabled = !isLoading && !speechBusy,
                onClick = { sendMessage(input) }
            ) {
                Icon(Icons.Default.Send, "Send", tint = cyan)
            }
        }
    }
}

// END OF CHATSCREEN

