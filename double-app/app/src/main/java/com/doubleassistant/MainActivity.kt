package com.doubleassistant

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DoubleApp() }
    }
}

private data class ChatLine(val text: String, val fromUser: Boolean)

@Composable
private fun DoubleApp(model: DoubleModelViewModel = viewModel()) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val modelState by model.state.collectAsState()
    val messages = remember {
        mutableStateListOf<ChatLine>().apply { addAll(ChatHistoryStore.load(context)) }
    }
    var draft by remember { mutableStateOf("") }
    var importStatus by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(modelState.modelInstalled) {
        if (modelState.modelInstalled && !modelState.ready && !modelState.loading) model.loadModel()
    }
    LaunchedEffect(modelState.busy, modelState.reply) {
        if (!modelState.busy && modelState.reply.isNotBlank() && messages.lastOrNull()?.text != modelState.reply) {
            messages.add(ChatLine(modelState.reply, false))
            ChatHistoryStore.save(context, messages)
        }
    }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                importStatus = "กำลังนำเข้าไฟล์โมเดล…"
                val result = withContext(Dispatchers.IO) { importModelFile(context, uri) }
                if (result.isSuccess) {
                    importStatus = "นำเข้าแล้ว กำลังเตรียมโมเดล…"
                    model.onModelImported()
                } else {
                    importStatus = result.exceptionOrNull()?.message ?: "นำเข้าโมเดลไม่สำเร็จ"
                }
            }
        }
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1020)) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DOUBLE", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        Text("ผู้ช่วย AI ส่วนตัว • ประมวลผลบนอุปกรณ์", color = Color(0xFF9CAAC5), fontSize = 12.sp)
                    }
                    Surface(color = if (modelState.ready) Color(0xFF173A34) else Color(0xFF343044), shape = RoundedCornerShape(20.dp)) {
                        Text(
                            if (modelState.ready) "READY" else "MODEL SETUP",
                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            color = if (modelState.ready) Color(0xFF7DE2B8) else Color(0xFFE1C7FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151E32)), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("โมเดล AI ในเครื่อง", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                modelState.loading -> "กำลังโหลดโมเดล อาจใช้เวลาสักครู่"
                                modelState.ready -> "โมเดลพร้อมใช้งาน • ประมวลผลบนเครื่อง"
                                modelState.modelInstalled -> "พบไฟล์โมเดลแล้ว แต่ยังไม่พร้อมใช้งาน"
                                else -> "ยังไม่มีโมเดล • เลือกไฟล์ .litertlm จากอุปกรณ์"
                            },
                            color = Color(0xFFB9C5DA),
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { modelPicker.launch(arrayOf("*/*")) }, enabled = !modelState.loading) {
                                Text("นำเข้าโมเดล")
                            }
                            if (modelState.modelInstalled && !modelState.ready && !modelState.loading) {
                                OutlinedButton(onClick = { model.loadModel() }) { Text("ลองโหลดใหม่") }
                            }
                        }
                        importStatus?.let { Text(it, color = Color(0xFFFFD18A), fontSize = 12.sp) }
                        modelState.error?.let { Text(it, color = Color(0xFFFFA6A6), fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (messages.isEmpty() && modelState.reply.isBlank()) {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Double พร้อมพัฒนา", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                        Text("แชต • ความจำในเครื่อง • เครื่องมือ • เสียง • Linux", color = Color(0xFF8797B2), fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(messages) { line ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start) {
                                Surface(color = if (line.fromUser) Color(0xFF294C80) else Color(0xFF18243A), shape = RoundedCornerShape(16.dp)) {
                                    Text(line.text, Modifier.padding(12.dp), color = Color.White, fontSize = 14.sp)
                                }
                            }
                        }
                        if (modelState.busy && modelState.reply.isNotBlank()) {
                            item {
                                Surface(color = Color(0xFF18243A), shape = RoundedCornerShape(16.dp)) {
                                    Text(modelState.reply, Modifier.padding(12.dp), color = Color.White, fontSize = 14.sp)
                                }
                            }
                        } else if (modelState.busy) {
                            item { Text("Double กำลังคิด…", color = Color(0xFF9CAAC5), fontSize = 12.sp) }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("พิมพ์ถึง Double…") },
                        shape = RoundedCornerShape(16.dp),
                        maxLines = 4
                    )
                    Button(onClick = {
                        val text = draft.trim()
                        if (text.isNotEmpty() && modelState.ready && !modelState.busy) {
                            messages.add(ChatLine(text, true))
                            ChatHistoryStore.save(context, messages)
                            model.send(text)
                            draft = ""
                        }
                    }, enabled = draft.isNotBlank() && modelState.ready && !modelState.busy) { Text("ส่ง") }
                }
            }
        }
    }
}

/** Copies a user-selected .litertlm model into app-private storage without bundling it in the APK. */
private fun importModelFile(context: Context, uri: Uri): Result<Unit> = runCatching {
    val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    require(displayName?.endsWith(".litertlm", ignoreCase = true) == true) {
        "ไฟล์โมเดลต้องเป็นนามสกุล .litertlm"
    }
    val target = File(context.filesDir, "double-model.litertlm")
    val temporary = File(context.filesDir, "double-model.tmp")
    context.contentResolver.openInputStream(uri).use { input ->
        requireNotNull(input) { "เปิดไฟล์ที่เลือกไม่ได้" }
        FileOutputStream(temporary).use { output -> input.copyTo(output) }
    }
    require(temporary.length() >= 1_000_000L) { "ไฟล์โมเดลมีขนาดเล็กผิดปกติ" }
    try {
        Files.move(
            temporary.toPath(),
            target.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING
        )
    } catch (_: AtomicMoveNotSupportedException) {
        // Same-directory replacement fallback for filesystems without atomic rename support.
        Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

private object ChatHistoryStore {
    private const val PREFS = "double_local_history"
    private const val KEY_MESSAGES = "messages"
    private const val MAX_MESSAGES = 500

    fun load(context: Context): List<ChatLine> = runCatching {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MESSAGES, "[]") ?: "[]"
        val json = org.json.JSONArray(raw)
        buildList {
            for (index in 0 until minOf(json.length(), MAX_MESSAGES)) {
                val item = json.getJSONObject(index)
                add(ChatLine(item.optString("text"), item.optBoolean("fromUser")))
            }
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, messages: List<ChatLine>) {
        val json = org.json.JSONArray()
        messages.takeLast(MAX_MESSAGES).forEach { line ->
            json.put(org.json.JSONObject().apply {
                put("text", line.text)
                put("fromUser", line.fromUser)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MESSAGES, json.toString())
            .apply()
    }
}
