package com.dipesh.pandaai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

private val PandaAccent = Color(0xFF9B75FF)
private val PandaPanel = Color(0xFF171923)
private data class ChatMessage(val text: String, val fromUser: Boolean)
private data class LaunchableApp(val label: String, val packageName: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PandaAiApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PandaAiApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var draft by remember { mutableStateOf("") }
    var callNumber by remember { mutableStateOf("") }
    var smsNumber by remember { mutableStateOf("") }
    var smsBody by remember { mutableStateOf("") }
    var appSearch by remember { mutableStateOf("") }
    val launchableApps = remember { mutableStateListOf<LaunchableApp>() }
    var cameraGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var audioGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var cameraVisible by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("Ready") }
    var selectedVoiceLanguage by remember { mutableStateOf("en-US") }
    var voiceMenuExpanded by remember { mutableStateOf(false) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    val preferences = remember(context) {
        context.getSharedPreferences("panda_ai_chat", android.content.Context.MODE_PRIVATE)
    }
    val messages = remember {
        mutableStateListOf<ChatMessage>().apply {
            val saved = preferences.getString("messages", null)
            if (!saved.isNullOrBlank()) {
                try {
                    val array = JSONArray(saved)
                    for (index in 0 until array.length()) {
                        val item = array.getJSONObject(index)
                        add(ChatMessage(item.optString("text"), item.optBoolean("fromUser")))
                    }
                } catch (_: Exception) {
                    clear()
                }
            }
            if (isEmpty()) add(ChatMessage("Hello! I'm Panda AI. Offline assistant mode is ready. Try a quick command below.", false))
        }
    }

    LaunchedEffect(messages.size) {
        val array = JSONArray()
        messages.forEach { message ->
            array.put(JSONObject().put("text", message.text).put("fromUser", message.fromUser))
        }
        preferences.edit().putString("messages", array.toString()).apply()
    }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val languageResult = engine?.setLanguage(Locale.forLanguageTag(selectedVoiceLanguage))
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    voiceStatus = "Selected voice is unavailable on this device"
                } else {
                    voiceStatus = "Voice ready"
                }
            } else {
                voiceStatus = "Text-to-speech unavailable"
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
            tts = null
        }
    }

    LaunchedEffect(selectedVoiceLanguage, tts) {
        val result = tts?.setLanguage(Locale.forLanguageTag(selectedVoiceLanguage))
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            voiceStatus = "Selected voice is unavailable on this device"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        cameraGranted = result[Manifest.permission.CAMERA] == true || cameraGranted
        audioGranted = result[Manifest.permission.RECORD_AUDIO] == true || audioGranted
        if (cameraGranted) cameraVisible = true
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spokenText.isNullOrEmpty()) {
                draft = listOf(draft.trim(), spokenText).filter { it.isNotEmpty() }.joinToString(" ")
                voiceStatus = "Voice captured"
            } else {
                voiceStatus = "No speech detected"
            }
        } else {
            voiceStatus = "Voice input cancelled"
        }
    }

    val exportChatLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            try {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Unable to open selected file")
                output.bufferedWriter().use { writer ->
                    writer.write("Panda AI chat export")
                    writer.newLine()
                    writer.newLine()
                    messages.forEach { message ->
                        writer.write(if (message.fromUser) "You: " else "Panda AI: ")
                        writer.write(message.text)
                        writer.newLine()
                        writer.newLine()
                    }
                }
                voiceStatus = "Chat export saved"
            } catch (_: Exception) {
                voiceStatus = "Could not save chat export"
            }
        } else {
            voiceStatus = "Chat export cancelled"
        }
    }

    fun sendMessage() {
        val text = draft.trim()
        if (text.isNotEmpty()) {
            messages.add(ChatMessage(text, true))
            messages.add(ChatMessage(AssistantEngine.reply(text), false))
            draft = ""
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = PandaAccent,
        background = Color(0xFF090A10),
        surface = PandaPanel
    )) {
        Scaffold(
            containerColor = Color(0xFF090A10),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("PANDA AI", style = MaterialTheme.typography.titleLarge)
                            Text("PERSONAL AI ASSISTANT", color = PandaAccent, style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF090A10))
                )
            },
            bottomBar = {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (!audioGranted) {
                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        } else {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.forLanguageTag(selectedVoiceLanguage))
                            }
                            try {
                                speechLauncher.launch(intent)
                                voiceStatus = "Listening…"
                            } catch (_: Exception) {
                                voiceStatus = "Speech recognition unavailable"
                            }
                        }
                    }) { Icon(Icons.Default.Mic, contentDescription = "Voice input", tint = PandaAccent) }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Message Panda AI...") },
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 3
                    )
                    IconButton(onClick = { sendMessage() }) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = PandaAccent)
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = {
                            if (cameraGranted) cameraVisible = !cameraVisible
                            else permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                        },
                        label = { Text(if (cameraVisible) "Hide camera" else "Camera") },
                        leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null) }
                    )
                    Box {
                        AssistChip(
                            onClick = { voiceMenuExpanded = true },
                            label = {
                                Text(
                                    when (selectedVoiceLanguage) {
                                        "ne-NP" -> "Voice: नेपाली"
                                        "hi-IN" -> "Voice: हिन्दी"
                                        else -> "Voice: English"
                                    }
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = voiceMenuExpanded,
                            onDismissRequest = { voiceMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("English") },
                                onClick = {
                                    selectedVoiceLanguage = "en-US"
                                    voiceMenuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("नेपाली") },
                                onClick = {
                                    selectedVoiceLanguage = "ne-NP"
                                    voiceMenuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("हिन्दी") },
                                onClick = {
                                    selectedVoiceLanguage = "hi-IN"
                                    voiceMenuExpanded = false
                                }
                            )
                        }
                    }
                    AssistChip(
                        onClick = {
                            tts?.speak(messages.lastOrNull { !it.fromUser }?.text ?: "Hello", TextToSpeech.QUEUE_FLUSH, null, "panda_reply")
                        },
                        label = { Text("Speak reply") }
                    )
                    AssistChip(
                        onClick = { tts?.stop(); voiceStatus = "Speech stopped" },
                        label = { Text("Stop voice") }
                    )
                    AssistChip(
                        onClick = {
                            messages.clear()
                            messages.add(ChatMessage("Chat cleared. What would you like to talk about?", false))
                        },
                        label = { Text("Clear chat") }
                    )
                    AssistChip(
                        onClick = { exportChatLauncher.launch("panda-ai-chat.txt") },
                        label = { Text("Export chat") }
                    )
                }
                Text(voiceStatus, color = PandaAccent, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                Text(
                    "OFFLINE MODE • CHAT STAYS ON THIS DEVICE",
                    color = Color(0xFF8BD5A8),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(onClick = { draft = "Hello Panda" }, label = { Text("Say hello") })
                    AssistChip(onClick = { draft = "What time is it?" }, label = { Text("Time") })
                    AssistChip(onClick = { draft = "What can you do?" }, label = { Text("Help") })
                    AssistChip(onClick = { draft = "How do I use the camera?" }, label = { Text("Camera help") })
                }
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = PandaPanel),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("APP LAUNCHER", color = PandaAccent, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Find and open apps installed on this phone. Panda AI only launches an app after you tap it.",
                            color = Color(0xFFB9BAC6),
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = appSearch,
                            onValueChange = { appSearch = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Search installed apps") },
                            singleLine = true
                        )
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                                    val apps = context.packageManager.queryIntentActivities(launcherIntent, 0)
                                        .map { info ->
                                            LaunchableApp(
                                                label = info.loadLabel(context.packageManager).toString(),
                                                packageName = info.activityInfo.packageName
                                            )
                                        }
                                        .distinctBy { it.packageName }
                                        .sortedBy { it.label.lowercase(Locale.ROOT) }
                                    launchableApps.clear()
                                    launchableApps.addAll(apps)
                                    voiceStatus = "Found ${apps.size} launchable apps"
                                }.onFailure {
                                    voiceStatus = "Could not load installed apps"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Load installed apps") }
                        val filteredApps = launchableApps.filter {
                            it.label.contains(appSearch, ignoreCase = true)
                        }.take(30)
                        if (launchableApps.isNotEmpty() && filteredApps.isEmpty()) {
                            Text("No matching apps", color = Color(0xFFB9BAC6))
                        }
                        filteredApps.forEach { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(app.label, color = Color.White, modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                                ?: throw IllegalStateException("App has no launch screen")
                                            context.startActivity(launchIntent)
                                        }.onFailure {
                                            voiceStatus = "Could not open ${app.label}"
                                        }
                                    }
                                ) { Text("Open") }
                            }
                        }
                        if (launchableApps.size > 30) {
                            Text("Showing up to 30 matching apps.", color = Color(0xFF9A9BA8), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = PandaPanel),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("PHONE ACTIONS", color = PandaAccent, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Actions open Android's own apps and settings. Review and confirm there before calling or sending.",
                            color = Color(0xFFB9BAC6),
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = callNumber,
                            onValueChange = { callNumber = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Phone number to dial") },
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                val number = callNumber.trim()
                                if (number.isBlank()) {
                                    voiceStatus = "Enter a phone number first"
                                } else {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
                                    }.onFailure { voiceStatus = "Could not open the phone dialer" }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Open dialer") }
                        Divider(color = Color(0xFF343544))
                        OutlinedTextField(
                            value = smsNumber,
                            onValueChange = { smsNumber = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Text message recipient") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = smsBody,
                            onValueChange = { smsBody = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Message draft") },
                            minLines = 2,
                            maxLines = 4
                        )
                        Button(
                            onClick = {
                                val number = smsNumber.trim()
                                if (number.isBlank() || smsBody.isBlank()) {
                                    voiceStatus = "Enter a recipient and message"
                                } else {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                                            data = Uri.parse("smsto:" + Uri.encode(number))
                                            putExtra("sms_body", smsBody)
                                        }
                                        context.startActivity(intent)
                                    }.onFailure { voiceStatus = "Could not open a messaging app" }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Review message in SMS app") }
                        Divider(color = Color(0xFF343544))
                        Text("SYSTEM SETTINGS", color = PandaAccent, style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                                    }.onFailure { voiceStatus = "Wi-Fi settings unavailable" }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Wi-Fi") }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                    }.onFailure { voiceStatus = "Bluetooth settings unavailable" }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Bluetooth") }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.parse("package:" + context.packageName)
                                            }
                                        )
                                    }.onFailure { voiceStatus = "App settings unavailable" }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("App info") }
                        }
                    }
                }
                AssistantCore(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
                )
                if (cameraVisible && cameraGranted) {
                    CameraPreview(Modifier.fillMaxWidth().height(220.dp), lifecycleOwner)
                }
                Text(
                    "YOUR ASSISTANT",
                    color = PandaAccent,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(messages) { message ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (message.fromUser) Color(0xFF332653) else PandaPanel,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        message.text,
                                        modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp),
                                        color = Color.White
                                    )
                                    if (!message.fromUser) {
                                        IconButton(
                                            onClick = {
                                                tts?.speak(message.text, TextToSpeech.QUEUE_FLUSH, null, "panda_message")
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.VolumeUp,
                                                contentDescription = "Read this reply aloud",
                                                tint = PandaAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantCore(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "assistant_core")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(88.dp)) {
            val coreRadius = size.minDimension * 0.28f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE7DFFF),
                        Color(0xFF9B75FF),
                        Color(0xFF5635A8),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f
            )
            drawCircle(
                color = Color(0xFFB99CFF).copy(alpha = 0.22f),
                radius = coreRadius * 1.55f,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFC7AFFF), Color(0xFF7047D2)),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                "PANDA CORE",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "VISUAL SYSTEM ONLINE",
                color = PandaAccent,
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                "AI model connection: not configured",
                color = Color(0xFF9A9BA8),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun CameraPreview(modifier: Modifier, lifecycleOwner: LifecycleOwner) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).also { view ->
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    try {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = view.surfaceProvider
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview
                        )
                    } catch (_: Exception) {
                        // Camera may be unavailable on an emulator or unsupported device.
                    }
                }, ContextCompat.getMainExecutor(ctx))
            }
        }
    )
}
