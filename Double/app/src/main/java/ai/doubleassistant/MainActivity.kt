package ai.doubleassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ai.doubleassistant.memory.MemoryRecord
import ai.doubleassistant.memory.MemoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Ink = Color(0xFF0A1118)
private val Panel = Color(0xFF14212B)
private val Mint = Color(0xFF75E2C1)
private val Muted = Color(0xFFA8B7C4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val memoryStore = MemoryStore(File(filesDir, "double/memory.properties"))
        setContent { DoubleApp(memoryStore) }
    }
}

private enum class Destination(val label: String, val symbol: String) {
    ASSISTANT("ผู้ช่วย", "✦"),
    MEMORY("ความจำ", "◈"),
    LINUX("Linux", "⌘"),
    SKILLS("ทักษะ", "◇"),
}

@Composable
private fun DoubleApp(memoryStore: MemoryStore) {
    var destination by remember { mutableStateOf(Destination.ASSISTANT) }
    MaterialTheme {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    Destination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = destination == item,
                            onClick = { destination = item },
                            icon = { Text(item.symbol) },
                            label = { Text(item.label) },
                        )
                    }
                }
            },
        ) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 18.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DOUBLE", color = Mint, style = MaterialTheme.typography.headlineMedium)
                        Text("PERSONAL AI SYSTEM", color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("LOCAL FIRST", color = Mint, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(18.dp))
                when (destination) {
                    Destination.ASSISTANT -> AssistantScreen()
                    Destination.MEMORY -> MemoryScreen(memoryStore)
                    Destination.LINUX -> StatusScreen(
                        title = "Linux Workspace",
                        detail = "พื้นที่ Linux แบบเปิดใช้เมื่อสั่งเท่านั้น",
                        status = "ยังไม่ติดตั้ง Runtime",
                        next = "ขั้นถัดไปต้องเชื่อม PRoot ARM64 พร้อมตรวจสอบการทำงานจริงบน Android",
                    )
                    Destination.SKILLS -> StatusScreen(
                        title = "Skill Engine",
                        detail = "ทักษะที่ Double เรียนรู้และเรียกใช้ซ้ำได้",
                        status = "ยังไม่มี Skill ที่เปิดใช้งาน",
                        next = "ระบบสร้างทักษะจะต้องผ่านการทดสอบและการอนุมัติก่อนนำมาใช้",
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantScreen() {
    var prompt by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("ผู้ช่วยส่วนตัว", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Double Core", color = Mint, style = MaterialTheme.typography.titleMedium)
                Text(
                    "โครงสร้างแอปใหม่กำลังพัฒนา ระบบวางแผนและเรียกใช้เครื่องมือจะทำงานในเครื่อง โดยต้องตรวจสอบผลก่อนแจ้งว่างานสำเร็จ",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("สถานะ: ยังไม่ได้เชื่อมโมเดลภาษาในเครื่อง", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.weight(1f))
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("บอก Double ว่าต้องการทำอะไร") },
            shape = RoundedCornerShape(16.dp),
            enabled = false,
            singleLine = true,
        )
        Text("ช่องสนทนาจะเปิดใช้งานเมื่อเชื่อม Local Model และ Agent Runtime ผ่านการทดสอบ", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MemoryScreen(store: MemoryStore) {
    val scope = rememberCoroutineScope()
    val records = remember { mutableStateListOf<MemoryRecord>() }
    var category by remember { mutableStateOf("preference") }
    var content by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(store) {
        val saved = withContext(Dispatchers.IO) { store.all() }
        records.clear()
        records.addAll(saved)
        loaded = true
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ความจำของ Double", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text("ข้อมูลเก็บในเครื่อง แก้ไขหรือลบได้ ไม่ส่งออกไปยังเซิร์ฟเวอร์", color = Muted, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(category, { category = it }, Modifier.fillMaxWidth(), label = { Text("หมวดหมู่") }, singleLine = true)
        OutlinedTextField(content, { content = it }, Modifier.fillMaxWidth(), label = { Text("สิ่งที่ต้องการบันทึก") })
        Button(
            enabled = loaded && category.isNotBlank() && content.isNotBlank(),
            onClick = {
                val value = content
                val group = category
                content = ""
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { store.put(group, value) }
                    records.add(saved)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("บันทึกความจำ") }
        Text("รายการที่บันทึกแล้ว · ${records.size}", color = Mint, style = MaterialTheme.typography.labelLarge)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(records, key = { it.id }) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(record.category, color = Mint, style = MaterialTheme.typography.labelMedium)
                            Text(record.content, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = {
                            scope.launch {
                                val deleted = withContext(Dispatchers.IO) { store.delete(record.id) }
                                if (deleted) records.remove(record)
                            }
                        }) { Text("ลบ") }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusScreen(title: String, detail: String, status: String, next: String) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(detail, color = Color.White)
                Text(status, color = Mint, style = MaterialTheme.typography.titleMedium)
                Text(next, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
