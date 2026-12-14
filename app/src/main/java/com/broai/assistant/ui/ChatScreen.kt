
package com.broai.assistant.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import com.broai.assistant.control.PhoneControlEngine
import com.broai.assistant.accessibility.BroAccessibilityService
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ChatScreen() {

    val context = LocalContext.current

    val keyStore = remember {
        ApiKeyStore(context.applicationContext)
    }

    val voiceEngine = remember {
        VoiceEngine(context.applicationContext)
    }

    val speechEngine = remember {
        SpeechEngine(context)
    }

    val phoneControl = remember {
        PhoneControlEngine(context)
    }

    val gemini = remember { GeminiClient() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val prefs = remember {
        context.getSharedPreferences(
            "bro_voice_settings", 0
        )
    }

    val cyan = Color(0xFF00E5FF)
    val green = Color(0xFF4ADE80)

    var selectedVoice by remember {
        mutableStateOf(
            prefs.getString("voice", "MAYA") ?: "MAYA"
        )
    }

    var language by remember {
        mutableStateOf(
            prefs.getString("language", "bn-IN") ?: "bn-IN"
        )
    }

    var voiceEnabled by remember {
        mutableStateOf(
            prefs.getBoolean("enabled", true)
        )
    }

    var controlEnabled by remember {
        mutableStateOf(
            prefs.getBoolean("phone_control", false)
        )
    }

    var accessibilityConnected by remember {
        mutableStateOf(
            BroAccessibilityService.isConnected()
        )
    }

    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var speechBusy by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf(
            "Hello Boss! আমি Bro AI।"
        )
    }

    DisposableEffect(voiceEngine, speechEngine) {

        onDispose {
            speechEngine.release()
            voiceEngine.release()
        }
    }

    LaunchedEffect(Unit) {

        while (true) {

            accessibilityConnected =
                BroAccessibilityService.isConnected()

            delay(1000)
        }
    }

    LaunchedEffect(selectedVoice) {

        voiceEngine.setVoice(selectedVoice)

        prefs.edit()
            .putString("voice", selectedVoice)
            .apply()
    }

    LaunchedEffect(language) {

        prefs.edit()
            .putString("language", language)
            .apply()
    }

    LaunchedEffect(voiceEnabled) {

        prefs.edit()
            .putBoolean("enabled", voiceEnabled)
            .apply()

        if (!voiceEnabled) {
            voiceEngine.stop()
        }
    }

    LaunchedEffect(controlEnabled) {

        prefs.edit()
            .putBoolean(
                "phone_control",
                controlEnabled
            )
            .apply()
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

            val intent = Intent(
                AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS
            )

            context.startActivity(intent)

        } catch (e: Exception) {

            reply(
                "Boss, Accessibility Settings খুলতে পারলাম না।"
            )
        }
    }

    fun executeAccessibility(
        command: String
    ): String? {

        val text = command
            .lowercase(Locale.ROOT)
            .trim()
            .trimEnd('.', '।', '?', '!')

        val action = when (text) {

            "হোমে যাও",
            "হোম স্ক্রিনে যাও",
            "go home",
            "home",
            "होम पर जाओ" -> "home"

            "পিছনে যাও",
            "ব্যাক করো",
            "go back",
            "back",
            "वापस जाओ" -> "back"

            "রিসেন্ট অ্যাপ খোলো",
            "recent apps",
            "open recent apps" -> "recent"

            "নোটিফিকেশন দেখাও",
            "open notifications",
            "show notifications" -> "notifications"

            else -> return null
        }

        val service =
            BroAccessibilityService.getInstance()

        if (service == null) {

            return "Boss, আগে Accessibility Permission চালু করো।"
        }

        val success = try {

            when (action) {

                "home" -> service.goHome()

                "back" -> service.goBack()

                "recent" -> service.openRecentApps()

                "notifications" ->
                    service.openNotifications()

                else -> false
            }

        } catch (e: Exception) {

            false
        }

        return if (success) {

            "ঠিক আছে Boss, নির্দেশ পালন করেছি।"

        } else {

            "দুঃখিত Boss, কাজটি করতে পারলাম না।"
        }
    }

    fun sendMessage(rawQuestion: String) {

        val question = rawQuestion.trim()

        if (
            question.isBlank() ||
            isLoading ||
            speechBusy
        ) return

        voiceEngine.stop()

        messages.add("You: $question")
        input = ""

        if (controlEnabled) {

            val normalized = question
                .lowercase(Locale.ROOT)
                .trim()
                .trimEnd('.', '।', '?', '!')

            val safeCommands = setOf(

                "ইউটিউব খোলো",
                "ইউটিউব খুলে দাও",
                "youtube খোলো",
                "open youtube",

                "হোয়াটসঅ্যাপ খোলো",
                "হোয়াটসঅ্যাপ খুলে দাও",
                "হোয়াটসঅ্যাপ খোলো",
                "whatsapp খোলো",
                "open whatsapp",

                "ক্রোম খোলো",
                "chrome খোলো",
                "open chrome",

                "আওয়াজ বাড়াও",
                "আওয়াজ বাড়াও",
                "ভলিউম বাড়াও",
                "ভলিউম বাড়াও",
                "volume up",
                "increase volume",

                "আওয়াজ কমাও",
                "আওয়াজ কমাও",
                "ভলিউম কমাও",
                "volume down",
                "decrease volume",

                "ব্যাটারি কত",
                "ব্যাটারি কত আছে",
                "চার্জ কত",
                "চার্জ কত আছে",
                "battery status",
                "battery percentage",

                "সেটিংস খোলো",
                "open settings",

                "यूट्यूब खोलो",
                "क्रोम खोलो",
                "आवाज बढ़ाओ",
                "आवाज कम करो",
                "बैटरी कितनी"
            )

            val localAnswer = try {

                executeAccessibility(question)
                    ?: if (normalized in safeCommands) {
                        phoneControl.execute(normalized)
                    } else {
                        null
                    }

            } catch (e: Exception) {

                "Boss, ফোনের কাজটি সম্পূর্ণ করতে পারলাম না।"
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
                    keyStore.getApiKey(),
                    question
                )

                reply(answer)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                messages.add(
                    "Bro AI: উত্তর পাওয়া যায়নি। আবার চেষ্টা করো।"
                )

            } finally {

                isLoading = false
            }
        }
    }

    fun startVoice() {

        if (
            speechBusy ||
            isLoading ||
            showSettings
        ) return

        voiceEngine.stop()

        speechBusy = true
        isListening = true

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

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {

                startVoice()

            } else {

                messages.add(
                    "Bro AI: Microphone Permission প্রয়োজন।"
                )
            }
        }

    if (showSettings) {

        SettingsScreen(
            onBack = {
                showSettings = false
            }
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
            .padding(12.dp)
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
                    color = cyan,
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

                    speechEngine.release()
                    voiceEngine.stop()

                    speechBusy = false
                    isListening = false
                    showSettings = true
                }
            ) {

                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = cyan
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1F2937)
            )
        ) {

            Column(
                modifier = Modifier.padding(10.dp)
            ) {

                Text(
                    text = "AI Voice",
                    color = cyan,
                    fontSize = 16.sp
                )

                Row(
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
                    horizontalArrangement =
                        Arrangement.spacedBy(6.dp)
                ) {

                    FilterChip(
                        selected = language == "bn-IN",
                        onClick = {
                            language = "bn-IN"
                        },
                        enabled = !speechBusy,
                        label = { Text("বাংলা") }
                    )

                    FilterChip(
                        selected = language == "hi-IN",
                        onClick = {
                            language = "hi-IN"
                        },
                        enabled = !speechBusy,
                        label = { Text("हिंदी") }
                    )

                    FilterChip(
                        selected = language == "en-IN",
                        onClick = {
                            language = "en-IN"
                        },
                        enabled = !speechBusy,
                        label = { Text("English") }
                    )
                }

                Row(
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

                Row {

                    TextButton(
                        enabled = !speechBusy && !isLoading,
                        onClick = {

                            voiceEngine.setVoice(
                                selectedVoice
                            )

                            val sample = when (language) {

                                "hi-IN" ->
                                    "नमस्ते बॉस, मैं $selectedVoice हूँ।"

                                "en-IN" ->
                                    "Hello Boss, I am $selectedVoice."

                                else ->
                                    "হ্যালো Boss, আমি $selectedVoice। বলো, তোমার জন্য কী করতে পারি?"
                            }

                            voiceEngine.speak(sample)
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

        Spacer(Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1F2937)
            )
        ) {

            Column(
                modifier = Modifier.padding(10.dp)
            ) {

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(
                        text = "Phone Control",
                        color = cyan,
                        modifier = Modifier.weight(1f)
                    )

                    Switch(
                        checked = controlEnabled,
                        onCheckedChange = {
                            controlEnabled = it
                        }
                    )
                }

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(
                        text = if (accessibilityConnected)
                            "Accessibility Connected"
                        else
                            "Accessibility Off",

                        color = if (accessibilityConnected)
                            green
                        else
                            Color.Gray,

                        fontSize = 12.sp,

                        modifier = Modifier.weight(1f)
                    )

                    TextButton(
                        onClick = {
                            openAccessibilitySettings()
                        }
                    ) {

                        Text("Permission")
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement =
                Arrangement.spacedBy(10.dp)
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
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (speechBusy || isLoading) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = cyan,
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(10.dp))

                Text(
                    text = when {

                        isListening ->
                            "Listening Boss..."

                        speechBusy ->
                            "Recognizing voice..."

                        else ->
                            "Bro AI is thinking..."
                    },
                    color = cyan
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        Row(
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            IconButton(
                enabled = !isLoading,
                onClick = {

                    if (speechBusy) {

                        speechEngine.release()
                        speechBusy = false
                        isListening = false

                    } else {

                        val permission =
                            context.checkSelfPermission(
                                Manifest.p
