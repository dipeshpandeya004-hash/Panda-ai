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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

private val PandaAccent = Color(0xFF65D9FF)
private val PandaPurple = Color(0xFF9B78FF)
private val PandaPanel = Color(0xFF11172A)
private val PandaBackground = Color(0xFF050816)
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
    var toolsExpanded by remember { mutableStateOf(false) }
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

    val chatListState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        val array = JSONArray()
        messages.forEach { message ->
            array.put(JSONObject().put("text", message.text).put("fromUser", message.fromUser))
        }
        preferences.edit().putString("messages", array.toString()).apply()
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) chatListState.animateScrollToItem(messages.lastIndex)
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
        background = PandaBackground,
        surface = PandaPanel
    )) {
        Scaffold(
            containerColor = PandaBackground,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("PANDA AI", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text("HOLOGRAPHIC INTELLIGENCE", color = PandaAccent, style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PandaBackground)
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
                    AssistChip(
                        onClick = { toolsExpanded = !toolsExpanded },
                        label = { Text(if (toolsExpanded) "Hide tools" else "Tools") }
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
                    "● LOCAL MODE • YOUR CHAT STAYS ON THIS DEVICE",
                    color = Color(0xFF7DE7C0),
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
                if (toolsExpanded) {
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
                    state = chatListState,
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
    val transition = rememberInfiniteTransition(label = "hologram_core")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 12000)),
        label = "core_orbit"
    )
    Column(
        modifier = modifier.padding(top = 12.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(218.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(210.dp)) {
                val c = center
                val radius = size.minDimension * 0.31f * pulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF66E7FF).copy(alpha = 0.24f), Color(0xFF8260FF).copy(alpha = 0.13f), Color.Transparent),
                        center = c,
                        radius = size.minDimension * 0.49f
                    ),
                    radius = size.minDimension * 0.49f,
                    center = c
                )
                drawCircle(color = PandaAccent.copy(alpha = 0.44f), radius = size.minDimension * 0.43f, center = c, style = Stroke(width = 1.4.dp.toPx()))
                drawCircle(color = PandaPurple.copy(alpha = 0.72f), radius = size.minDimension * 0.36f, center = c, style = Stroke(width = 2.dp.toPx()))
                drawArc(
                    color = PandaAccent.copy(alpha = 0.95f),
                    startAngle = orbit,
                    sweepAngle = 112f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(c.x - size.minDimension * 0.43f, c.y - size.minDimension * 0.43f),
                    size = androidx.compose.ui.geometry.Size(size.minDimension * 0.86f, size.minDimension * 0.86f),
                    style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
                drawArc(
                    color = PandaPurple.copy(alpha = 0.9f),
                    startAngle = 180f - orbit * 0.65f,
                    sweepAngle = 88f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(c.x - size.minDimension * 0.36f, c.y - size.minDimension * 0.36f),
                    size = androidx.compose.ui.geometry.Size(size.minDimension * 0.72f, size.minDimension * 0.72f),
                    style = Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
                drawCircle(color = PandaAccent.copy(alpha = 0.18f), radius = radius * 1.45f, center = c)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFE9FCFF), Color(0xFF70DEFF), Color(0xFF5578FF), Color(0xFF6739C7)),
                        center = androidx.compose.ui.geometry.Offset(c.x - radius * 0.28f, c.y - radius * 0.34f),
                        radius = radius * 1.75f
                    ),
                    radius = radius,
                    center = c
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.48f),
                    radius = radius * 0.13f,
                    center = androidx.compose.ui.geometry.Offset(c.x - radius * 0.34f, c.y - radius * 0.42f)
                )
            }
        }
        Text("PANDA CORE", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text("HOLOGRAPHIC SYSTEM ONLINE", color = PandaAccent, style = MaterialTheme.typography.labelSmall)
        Text("Offline assistant • AI model not connected", color = Color(0xFF929DB8), style = MaterialTheme.typography.labelSmall)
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
