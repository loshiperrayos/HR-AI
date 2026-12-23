package com.loshiperrayos.hrai

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Navy = Color(0xFF071326)
private val Panel = Color(0xFF10233F)
private val Blue = Color(0xFF168BFF)
private val Cyan = Color(0xFF39D7FF)
private val White = Color(0xFFF4F8FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HRApp(this) }
    }
}

data class ChatMessage(val text: String, val fromUser: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HRApp(context: Context) {
    val prefs = remember { context.getSharedPreferences("hr_ai", Context.MODE_PRIVATE) }
    var apiKey by remember { mutableStateOf(prefs.getString("gemini_key", "") ?: "") }
    var showSettings by remember { mutableStateOf(apiKey.isBlank()) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf(ChatMessage("¡Hola! Soy HR AI, tu asistente de Los Hiper Rayos. ¿En qué te ayudo?", false)) }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(primary = Blue, background = Navy, surface = Panel, onSurface = White)) {
        Scaffold(containerColor = Navy, topBar = {
            TopAppBar(
                title = { Column {
                    Text("HR AI", fontWeight = FontWeight.Black, fontSize = 22.sp, color = White)
                    Text("LOS HIPER RAYOS  •  GEMINI", fontSize = 10.sp, color = Cyan, letterSpacing = 1.5.sp)
                } },
                actions = {
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Configuración", tint = Cyan) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy)
            )
        }, bottomBar = {
            Row(Modifier.fillMaxWidth().background(Panel).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                    placeholder = { Text("Escribe a HR AI…", color = Color.LightGray) },
                    shape = RoundedCornerShape(22.dp), maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Blue, unfocusedBorderColor = Color(0xFF294568), focusedTextColor = White, unfocusedTextColor = White)
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        val prompt = input.trim()
                        if (prompt.isNotEmpty() && !busy) {
                            input = ""; messages.add(ChatMessage(prompt, true)); busy = true; error = ""
                            scope.launch {
                                val answer = askGemini(apiKey, prompt)
                                messages.add(ChatMessage(answer, false))
                                if (answer.startsWith("Error:")) error = answer
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && input.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Blue)
                ) { Icon(Icons.Default.Send, "Enviar", tint = White) }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Brush.verticalGradient(listOf(Navy, Color(0xFF0A1D36))))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Brush.linearGradient(listOf(Blue, Cyan)), CircleShape), contentAlignment = Alignment.Center) {
                        Text("HR", color = White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Asistente HR", color = White, fontWeight = FontWeight.Bold)
                        Text(if (busy) "Pensando…" else "En línea cuando configures Gemini", color = Cyan, fontSize = 11.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { messages.clear(); messages.add(ChatMessage("Chat nuevo. ¿Qué hacemos?", false)) }) {
                        Icon(Icons.Default.Add, "Nuevo chat", tint = Cyan)
                    }
                }
                HorizontalDivider(color = Color(0xFF1C385A))
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { msg ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start) {
                            Surface(color = if (msg.fromUser) Color(0xFF0759A8) else Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 310.dp)) {
                                Text(msg.text, Modifier.padding(14.dp), color = White, fontSize = 14.sp)
                            }
                        }
                    }
                    if (busy) item { Text("HR AI está escribiendo…", color = Cyan, modifier = Modifier.padding(8.dp)) }
                }
                if (error.isNotBlank()) Text(error, color = Color(0xFFFF8A8A), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontSize = 11.sp)
            }
        }
        if (showSettings) {
            var draft by remember { mutableStateOf(apiKey) }
            AlertDialog(
                onDismissRequest = { if (apiKey.isNotBlank()) showSettings = false },
                title = { Text("Configurar Gemini", color = White) },
                text = {
                    Column {
                        Text("Pega tu propia API key de Google AI Studio. No la compartas con nadie.", color = Color.LightGray, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("Gemini API key") }, singleLine = true)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        apiKey = draft.trim()
                        prefs.edit().putString("gemini_key", apiKey).apply()
                        showSettings = false
                    }) { Text("Guardar", color = Cyan) }
                },
                dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cerrar", color = Color.LightGray) } },
                containerColor = Panel
            )
        }
    }
}

private suspend fun askGemini(key: String, prompt: String): String = withContext(Dispatchers.IO) {
    if (key.isBlank()) return@withContext "Error: configura tu API key de Gemini en Ajustes."
    try {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + java.net.URLEncoder.encode(key, "UTF-8"))
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        val body = JSONObject().put("contents", org.json.JSONArray().put(JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", prompt))))).toString()
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val responseCode = connection.responseCode
        val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        connection.disconnect()
        if (responseCode !in 200..299) {
            val detail = try {
                JSONObject(response).optJSONObject("error")?.optString("message").orEmpty()
            } catch (_: Exception) { "" }
            val safeDetail = detail.take(240)
            return@withContext if (safeDetail.isNotBlank()) {
                "Error HTTP $responseCode: $safeDetail"
            } else {
                "Error HTTP $responseCode. Google no entregó más detalles."
            }
        }
        JSONObject(response).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text") ?: "No recibí una respuesta de Gemini."
    } catch (e: Exception) {
        "Error: No se pudo conectar con Gemini. Comprueba tu internet e inténtalo de nuevo."
    }
}
