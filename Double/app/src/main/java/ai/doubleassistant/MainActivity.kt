package ai.doubleassistant

import android.os.Bundle
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ai.doubleassistant.memory.MemoryRecord
import ai.doubleassistant.memory.MemoryStore
import ai.doubleassistant.skills.SkillDefinition
import ai.doubleassistant.skills.SkillRegistry
import ai.doubleassistant.skills.SkillStep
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
        val skillRegistry = SkillRegistry(File(filesDir, "double/skills.properties"))
        val modelRuntime = (application as DoubleApplication).modelRuntime
        val savedModelPath = getSharedPreferences("double_local_model", MODE_PRIVATE).getString("model_path", null)
        val savedModel = savedModelPath?.let(::File)
        if (savedModel?.isFile == true) modelRuntime.load(savedModel)
        setContent { DoubleApp(memoryStore, skillRegistry, modelRuntime) }
    }
}

private enum class Destination(val label: String, val symbol: String) {
    ASSISTANT("ผู้ช่วย", "✦"),
    MEMORY("ความจำ", "◈"),
    LINUX("Linux", "⌘"),
    SKILLS("ทักษะ", "◇"),
}

@Composable
private fun DoubleApp(
    memoryStore: MemoryStore,
    skillRegistry: SkillRegistry,
    modelRuntime: LocalModelRuntime,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val displayName = withContext(Dispatchers.IO) {
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                    } ?: error("อ่านชื่อไฟล์โมเดลไม่ได้")
                    require(displayName.endsWith(".litertlm", ignoreCase = true)) {
                        "กรุณาเลือกไฟล์นามสกุล .litertlm"
                    }
                    val target = File(context.filesDir, "double/models/model-${System.currentTimeMillis()}.litertlm")
                    val temporary = File(target.parentFile, target.name + ".part")
                    withContext(Dispatchers.IO) {
                        target.parentFile?.mkdirs()
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("เปิดไฟล์โมเดลไม่ได้")
                        input.use { source -> temporary.outputStream().use { sink -> source.copyTo(sink) } }
                        if (!temporary.renameTo(target)) {
                            temporary.copyTo(target, overwrite = true)
                            temporary.delete()
                        }
                    }
                    modelRuntime.load(target)
                } catch (error: Exception) {
                    modelRuntime.reportImportError(error.message ?: "นำเข้าโมเดลไม่สำเร็จ")
                }
            }
        }
    }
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
                    Destination.ASSISTANT -> AssistantScreen(modelRuntime) { modelPicker.launch(arrayOf("*/*")) }
                    Destination.MEMORY -> MemoryScreen(memoryStore)
                    Destination.LINUX -> StatusScreen(
                        title = "Linux Workspace",
                        detail = "พื้นที่ Linux แบบเปิดใช้เมื่อสั่งเท่านั้น",
                        status = "ยังไม่ติดตั้ง Runtime",
                        next = "ขั้นถัดไปต้องเชื่อม PRoot ARM64 พร้อมตรวจสอบการทำงานจริงบน Android",
                    )
                    Destination.SKILLS -> SkillsScreen(skillRegistry)
                }
            }
        }
    }
}

@Composable
private fun AssistantScreen(runtime: LocalModelRuntime, onChooseModel: () -> Unit) {
    val state by runtime.state.collectAsState()
    var prompt by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ผู้ช่วยส่วนตัว", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DOUBLE CORE", color = Mint, style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        state.loading -> "กำลังเตรียมโมเดล AI ในเครื่อง..."
                        state.ready -> "พร้อมใช้งาน · " + (state.modelName ?: "Local model")
                        else -> "ยังไม่มีโมเดล AI ในเครื่อง"
                    },
                    color = if (state.ready) Mint else Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onChooseModel, modifier = Modifier.fillMaxWidth(), enabled = !state.loading) {
                    Text(if (state.ready) "เปลี่ยนโมเดล AI" else "เลือกไฟล์โมเดล .litertlm")
                }
                state.error?.let { Text(it, color = Color(0xFFFF9B91), style = MaterialTheme.typography.bodySmall) }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.reply.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Text(state.reply, color = Color.White, modifier = Modifier.padding(14.dp))
                }
            } else if (state.ready) {
                Text("โมเดลทำงานในเครื่อง ข้อความไม่ถูกส่งไปยัง API ภายนอก", color = Muted, style = MaterialTheme.typography.bodySmall)
            } else {
                Text(
                    "เลือกไฟล์โมเดล .litertlm ที่ดาวน์โหลดไว้ในโทรศัพท์ก่อน จึงจะเริ่มสนทนาได้",
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("พิมพ์ข้อความถึง Double") },
            shape = RoundedCornerShape(16.dp),
            enabled = state.ready && !state.busy,
            singleLine = false,
            maxLines = 4,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val request = prompt.trim()
                    prompt = ""
                    runtime.send(request)
                },
                modifier = Modifier.weight(1f),
                enabled = state.ready && !state.busy && prompt.isNotBlank(),
            ) { Text("ส่งข้อความ") }
            if (state.busy) {
                TextButton(onClick = runtime::stop) { Text("หยุด") }
            }
        }
        if (state.busy) {
            Text("Double กำลังคิด...", color = Mint, style = MaterialTheme.typography.labelSmall)
        }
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
private fun SkillsScreen(registry: SkillRegistry) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val skills = remember(refresh) { registry.all() }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ทักษะของ Double", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(
            "บันทึกเป็น Workflow ที่ตรวจสอบได้ ต้องอนุมัติก่อนเปิดใช้ และยังไม่รันคำสั่งจริงจนกว่าจะเชื่อม Tool Engine",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("ชื่อทักษะ") }, singleLine = true)
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("อธิบายสิ่งที่ทักษะทำ") })
        Button(
            enabled = name.isNotBlank() && description.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val slug = name.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .take(32)
                    .let { if (it.length < 3) "skill" else it }
                val safeId = slug + "_" + System.currentTimeMillis().toString().takeLast(8)
                val result = registry.propose(
                    SkillDefinition(
                        id = safeId,
                        name = name.trim(),
                        version = 1,
                        description = description.trim(),
                        steps = listOf(
                            SkillStep(
                                id = "review_request",
                                tool = "user_confirmed",
                                purpose = "Review and confirm the requested workflow",
                                requiredArguments = emptySet(),
                            ),
                        ),
                    ),
                )
                if (result is ai.doubleassistant.skills.SkillValidation.Valid) {
                    name = ""
                    description = ""
                    refresh++
                }
            },
        ) { Text("สร้างฉบับร่าง") }
        Text("ทักษะที่บันทึก · ${skills.size}  |  เปิดใช้งาน · ${skills.count { it.enabled && it.approved }}", color = Mint, style = MaterialTheme.typography.labelLarge)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(skills, key = { it.id }) { skill ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(skill.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("ID: ${skill.id} · v${skill.version}", color = Mint, style = MaterialTheme.typography.labelSmall)
                        Text(skill.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                        Text(
                            when {
                                skill.enabled && skill.approved -> "อนุมัติแล้ว"
                                skill.approved -> "อนุมัติแล้ว · ปิดใช้งาน"
                                else -> "รออนุมัติ"
                            },
                            color = Mint,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!skill.approved) {
                                Button(onClick = {
                                    registry.approveAndEnable(skill.id)
                                    refresh++
                                }) { Text("อนุมัติและเปิดใช้") }
                            } else if (skill.enabled) {
                                TextButton(onClick = {
                                    registry.disable(skill.id)
                                    refresh++
                                }) { Text("ปิดใช้งาน") }
                            }
                        }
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
