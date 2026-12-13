package com.broai.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.broai.assistant.data.ApiKeyStore

@Composable
fun SettingsScreen(onBack: () -> Unit) {

    val context = LocalContext.current
    val store = remember {
        ApiKeyStore(context.applicationContext)
    }

    var apiKey by remember {
        mutableStateOf(store.getApiKey())
    }

    var status by remember {
        mutableStateOf("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {

        Text(
            text = "BRO AI SETTINGS",
            color = Color(0xFF00E5FF),
            fontSize = 26.sp
        )

        Spacer(Modifier.height(24.dp))

        Text("Gemini API Key")

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation =
                PasswordVisualTransformation(),
            placeholder = {
                Text("Enter API Key")
            }
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                if (apiKey.isNotBlank()) {
                    store.saveApiKey(apiKey)
                    status = "API Key saved!"
                } else {
                    status = "Enter API Key first"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SAVE API KEY")
        }

        OutlinedButton(
            onClick = {
                store.clearApiKey()
                apiKey = ""
                status = "API Key deleted"
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("DELETE API KEY")
        }

        Text(
            text = status,
            color = Color(0xFF00E5FF)
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("BACK TO CHAT")
        }
    }
}
