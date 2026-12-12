package com.doubleassistant

import android.os.Bundle
import android.content.Context
import org.json.JSONArray
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DoubleApp() }
    }
}

private data class ChatLine(val text: String, val fromUser: Boolean)

@Composable
private fun DoubleApp() {
    val context = LocalContext.current
    val messages = remember {
        mutableStateListOf<ChatLine>().apply { addAll(ChatHistoryStore.load(context)) }
    }
    var draft by remember { mutableStateOf("") }
    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1020)) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DOUBLE", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        Text("ผู้ช่วย AI ส่วนตัว • ทำงานบนอุปกรณ์", color = Color(0xFF9CAAC5), fontSize = 12.sp)
                    }
                    Surface(color = Color(0xFF173A34), shape = CircleShape) {
                        Text("LOCAL", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Color(0xFF7DE2B8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151E32)), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("สถานะระบบ", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        Text("แอปใหม่ • โหมดออฟไลน์เป็นหลัก", color = Color(0xFFB9C5DA), fontSize = 13.sp)
                        Text("ยังไม่ได้เชื่อมโมเดล AI ในเครื่อง — จะไม่แสร้งตอบว่าเป็น AI", color = Color(0xFFFFD18A), fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (messages.isEmpty()) {
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("พร้อมเริ่มต้น", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        Text("Double จะทำงานบนโทรศัพท์เครื่องนี้", color = Color(0xFF9CAAC5), fontSize = 13.sp)
                        Text("แชต • ความจำ • เครื่องมือ • เสียง • Linux", color = Color(0xFF71819F), fontSize = 12.sp)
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
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f), placeholder = { Text("พิมพ์ถึง Double…") }, shape = RoundedCornerShape(16.dp), maxLines = 4)
                    Button(onClick = {
                        val text = draft.trim()
                        if (text.isNotEmpty()) {
                            messages.add(ChatLine(text, true))
                            ChatHistoryStore.save(context, messages)
                            draft = ""
                        }
                    }, enabled = draft.isNotBlank()) { Text("ส่ง") }
                }
            }
        }
    }
}

/** Stores chat transcript locally on this device. This is history, not semantic AI memory. */
private object ChatHistoryStore {
    private const val PREFS = "double_local_history"
    private const val KEY_MESSAGES = "messages"
    private const val MAX_MESSAGES = 500

    fun load(context: Context): List<ChatLine> = runCatching {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MESSAGES, "[]") ?: "[]"
        val json = JSONArray(raw)
        buildList {
            for (index in 0 until minOf(json.length(), MAX_MESSAGES)) {
                val item = json.getJSONObject(index)
                add(ChatLine(item.optString("text"), item.optBoolean("fromUser")))
            }
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, messages: List<ChatLine>) {
        val json = JSONArray()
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
