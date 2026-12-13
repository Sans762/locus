package com.doubleassistant

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doubleassistant.agent.AgentChatCoordinator
import com.doubleassistant.agent.AgentChatPending
import com.doubleassistant.agent.AgentChatResult
import com.doubleassistant.agent.AgentOutcome
import com.doubleassistant.agent.AndroidToolProvider
import com.doubleassistant.agent.PendingToolCall
import com.doubleassistant.agent.ToolCall
import com.doubleassistant.runtime.ChatTurn
import com.doubleassistant.runtime.LocalModelSession
import com.doubleassistant.runtime.ModelDescriptor
import com.doubleassistant.runtime.ModelFileStore
import com.doubleassistant.storage.DoubleDatabase
import com.doubleassistant.storage.MemoryRecord
import com.doubleassistant.storage.MemoryBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val Ink = Color(0xFF0A0D14)
private val Panel = Color(0xFF151B27)
private val Accent = Color(0xFF7CE7C4)
private val Muted = Color(0xFF9AA7B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DoubleRoot() }
    }
}

@Composable
private fun DoubleRoot() {
    var selected by remember { mutableStateOf(0) }
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val modelStore = remember { ModelFileStore(context) }
    val database = remember { DoubleDatabase(context) }
    val session = remember { LocalModelSession() }
    val androidTools = remember { AndroidToolProvider(context, database) }
    val agentChat = remember { AgentChatCoordinator(session, androidTools.executor) }

    var model by remember { mutableStateOf<ModelDescriptor?>(null) }
    var modelReady by remember { mutableStateOf(false) }
    var modelStatus by remember { mutableStateOf("No GGUF model imported") }
    var busy by remember { mutableStateOf(false) }
    var messages by remember { mutableStateOf(emptyList<ChatTurn>()) }
    var memories by remember { mutableStateOf(emptyList<MemoryRecord>()) }
    var agentOutput by remember { mutableStateOf("No tool action has been run yet.") }
    var agentPackage by remember { mutableStateOf("") }
    var agentBusy by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingToolCall?>(null) }
    var pendingConversation by remember { mutableStateOf<AgentChatPending?>(null) }
    var auditEntries by remember { mutableStateOf(emptyList<String>()) }
    var backupStatus by remember { mutableStateOf("Portable encrypted backup. Use the same passphrase when restoring on another phone.") }
    var backupPassphrase by remember { mutableStateOf("") }
    val memoryBackup = remember { MemoryBackup() }

    val memoryExportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val passphrase = backupPassphrase
            backupPassphrase = ""
            backupStatus = "Encrypting portable memory backup..."
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    memoryBackup.encrypt(database.exportMemoryJson(), passphrase)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("Cannot open the selected backup destination.")
                }
                backupStatus = "Encrypted backup exported."
            }.onFailure { backupStatus = "Export failed: " + (it.message ?: it.javaClass.simpleName) }
        } else {
            backupPassphrase = ""
        }
    }
    val memoryImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val passphrase = backupPassphrase
            backupPassphrase = ""
            backupStatus = "Checking portable encrypted backup..."
            runCatching {
                val imported = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= MemoryBackup.MAX_BACKUP_BYTES) { "Backup exceeds the 17 MB encrypted-file limit." }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray().also { require(it.isNotEmpty()) { "Backup is empty." } }
                    } ?: error("Cannot read selected backup.")
                    val json = memoryBackup.decrypt(bytes, passphrase)
                    database.importMemoryJson(json)
                }
                memories = withContext(Dispatchers.IO) { database.searchMemories() }
                backupStatus = "Restored $imported new memories. Existing records were preserved."
            }.onFailure { backupStatus = "Restore failed: " + (it.message ?: it.javaClass.simpleName) }
        } else {
            backupPassphrase = ""
        }
    }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                modelReady = false
                modelStatus = "Importing model into private storage..."
                try {
                    val imported = modelStore.importModel(uri)
                    model = imported
                    modelStatus = "Loading local model..."
                    session.load(imported.path, contextSize = 4096, threads = 6)
                    modelReady = true
                    modelStatus = "Local model ready"
                } catch (error: Throwable) {
                    modelStatus = "Model setup failed: " + (error.message ?: error.javaClass.simpleName)
                } finally {
                    busy = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        messages = withContext(Dispatchers.IO) { database.loadChat() }
        memories = withContext(Dispatchers.IO) { database.searchMemories() }
        auditEntries = withContext(Dispatchers.IO) { database.loadAudit() }
        model = withContext(Dispatchers.IO) { modelStore.active() }
        val saved = model
        if (saved != null) {
            busy = true
            modelStatus = "Loading saved local model..."
            try {
                session.load(saved.path, contextSize = 4096, threads = 6)
                modelReady = true
                modelStatus = "Local model ready"
            } catch (error: Throwable) {
                modelStatus = "Model load failed: " + (error.message ?: error.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    DisposableEffect(session, database) {
        onDispose {
            session.close()
            database.close()
        }
    }

    fun applyAgentOutcome(outcome: AgentOutcome) {
        when (outcome) {
            is AgentOutcome.Completed -> {
                agentOutput = outcome.output
                pendingAction = null
            }
            is AgentOutcome.NeedsApproval -> {
                pendingAction = outcome.pending
                agentOutput = "Approval required before this action can run."
            }
            is AgentOutcome.Rejected -> {
                agentOutput = outcome.reason
                pendingAction = null
            }
            is AgentOutcome.Failed -> {
                agentOutput = outcome.reason
                pendingAction = null
            }
        }
    }

    fun runDeviceCheck() {
        scope.launch {
            agentBusy = true
            try {
                val outcome = withContext(Dispatchers.IO) {
                    androidTools.executor.execute(ToolCall("device.status", "{}"))
                }
                applyAgentOutcome(outcome)
                auditEntries = withContext(Dispatchers.IO) { database.loadAudit() }
            } catch (error: Throwable) {
                agentOutput = error.message ?: "Device tool failed."
            } finally {
                agentBusy = false
            }
        }
    }

    fun prepareOpenApp() {
        val packageName = agentPackage.trim()
        if (packageName.isEmpty()) return
        scope.launch {
            agentBusy = true
            try {
                val arguments = JSONObject().put("package", packageName).toString()
                val outcome = withContext(Dispatchers.IO) {
                    androidTools.executor.execute(ToolCall("app.open", arguments))
                }
                pendingConversation = null
                applyAgentOutcome(outcome)
                auditEntries = withContext(Dispatchers.IO) { database.loadAudit() }
            } catch (error: Throwable) {
                agentOutput = error.message ?: "Could not prepare app launch."
            } finally {
                agentBusy = false
            }
        }
    }

    fun resolveApproval(approved: Boolean) {
        val pending = pendingAction ?: return
        val conversation = pendingConversation
        scope.launch {
            agentBusy = true
            try {
                if (conversation != null) {
                    val result = withContext(Dispatchers.IO) {
                        agentChat.resolveApproval(conversation, approved)
                    }
                    pendingConversation = null
                    pendingAction = null
                    when (result) {
                        is AgentChatResult.Answer -> {
                            val answer = ChatTurn("assistant", result.text)
                            messages = messages + answer
                            withContext(Dispatchers.IO) { database.insertChat(answer) }
                        }
                        is AgentChatResult.ApprovalRequired -> {
                            pendingConversation = result.pending
                            pendingAction = result.pending.tool
                            agentOutput = "Another action needs your approval."
                        }
                        is AgentChatResult.Failure -> {
                            val errorTurn = ChatTurn("assistant", "Agent error: " + result.message)
                            messages = messages + errorTurn
                            withContext(Dispatchers.IO) { database.insertChat(errorTurn) }
                        }
                    }
                } else {
                    val outcome = withContext(Dispatchers.IO) {
                        androidTools.executor.approve(pending, approved)
                    }
                    applyAgentOutcome(outcome)
                }
                auditEntries = withContext(Dispatchers.IO) { database.loadAudit() }
            } catch (error: Throwable) {
                agentOutput = error.message ?: "Approval action failed."
                pendingAction = null
                pendingConversation = null
            } finally {
                agentBusy = false
            }
        }
    }

    fun sendMessage(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || !modelReady || busy || pendingConversation != null) return
        val userTurn = ChatTurn("user", cleaned)
        val updated = messages + userTurn
        messages = updated
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { database.insertChat(userTurn) }
                when (val result = agentChat.respond(updated.takeLast(20))) {
                    is AgentChatResult.Answer -> {
                        val answer = ChatTurn("assistant", result.text)
                        messages = messages + answer
                        withContext(Dispatchers.IO) { database.insertChat(answer) }
                    }
                    is AgentChatResult.ApprovalRequired -> {
                        pendingConversation = result.pending
                        pendingAction = result.pending.tool
                        agentOutput = "Double needs your approval before opening an app."
                        selected = 2
                    }
                    is AgentChatResult.Failure -> {
                        val errorTurn = ChatTurn("assistant", "Agent error: " + result.message)
                        messages = messages + errorTurn
                        withContext(Dispatchers.IO) { database.insertChat(errorTurn) }
                    }
                }
            } catch (error: Throwable) {
                val errorTurn = ChatTurn("assistant", "Local agent error: " + (error.message ?: error.javaClass.simpleName))
                messages = messages + errorTurn
                withContext(Dispatchers.IO) { database.insertChat(errorTurn) }
            } finally {
                busy = false
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Ink,
            surface = Panel,
            onBackground = Color(0xFFF4F7FB),
            onSurface = Color(0xFFF4F7FB)
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            androidx.compose.material3.Scaffold(
                containerColor = Ink,
                bottomBar = {
                    NavigationBar(containerColor = Panel) {
                        listOf("Chat", "Memory", "Agent", "Settings").forEachIndexed { index, label ->
                            NavigationBarItem(
                                selected = selected == index,
                                onClick = { selected = index },
                                icon = { Text(listOf("◉", "▤", "⌘", "⚙")[index], fontSize = 18.sp) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (selected) {
                        0 -> ChatScreen(
                            modelReady = modelReady,
                            modelStatus = modelStatus,
                            messages = messages,
                            busy = busy,
                            waitingApproval = pendingConversation != null,
                            onSend = ::sendMessage,
                            onCancel = { session.cancel() }
                        )
                        1 -> MemoryScreen(
                            memories = memories,
                            onSave = { category, title, content, tags ->
                                scope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) { database.saveMemory(category, title, content, tags) }
                                        memories = withContext(Dispatchers.IO) { database.searchMemories() }
                                    }
                                }
                            },
                            onUpdate = { id, category, title, content, tags ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { database.updateMemory(id, category, title, content, tags) }
                                    memories = withContext(Dispatchers.IO) { database.searchMemories() }
                                }
                            },
                            onSearch = { query ->
                                scope.launch { memories = withContext(Dispatchers.IO) { database.searchMemories(query) } }
                            },
                            onDelete = { id ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { database.deleteMemory(id) }
                                    memories = withContext(Dispatchers.IO) { database.searchMemories() }
                                }
                            }
                        )
                        2 -> AgentScreen(
                            busy = agentBusy,
                            output = agentOutput,
                            packageName = agentPackage,
                            onPackageChange = { agentPackage = it },
                            onDeviceCheck = ::runDeviceCheck,
                            onPrepareOpenApp = ::prepareOpenApp,
                            pending = pendingAction,
                            onApproval = ::resolveApproval,
                            audit = auditEntries,
                            availableTools = androidTools.availableTools().map { it.name }
                        )
                        else -> SettingsScreen(
                            model = model,
                            status = modelStatus,
                            busy = busy,
                            onImport = {
                                modelPicker.launch(arrayOf("application/octet-stream", "application/x-gguf", "*/*"))
                            },
                            onExportMemory = { passphrase ->
                                backupPassphrase = passphrase
                                memoryExportPicker.launch("Double-memory-backup.json")
                            },
                            onImportMemory = { passphrase ->
                                backupPassphrase = passphrase
                                memoryImportPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            backupStatus = backupStatus,
                            onDownload = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://huggingface.co/ggml-org/Qwen3.5-4B-GGUF/resolve/main/Qwen3.5-4B-Q4_K_M.gguf")
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(kicker: String, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(kicker.uppercase(), color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text(title, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun ChatScreen(
    modelReady: Boolean,
    modelStatus: String,
    messages: List<ChatTurn>,
    busy: Boolean,
    waitingApproval: Boolean,
    onSend: (String) -> Unit,
    onCancel: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Header("Personal AI system", "Double", "Private local inference · agent tools with approval")
        StatusCard(modelStatus, modelReady)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Start a conversation.", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (modelReady) "Your model is running locally on this phone."
                            else "Import a GGUF model in Settings to enable local chat.",
                            color = Muted,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            items(messages) { turn ->
                val user = turn.role == "user"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = if (user) Color(0xFF20372F) else Panel)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(if (user) "YOU" else "DOUBLE", color = if (user) Accent else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(turn.content, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                enabled = modelReady && !busy && !waitingApproval,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        if (waitingApproval) "Resolve the pending approval in Agent"
                        else if (modelReady) "Message Double..."
                        else "Import a local model first"
                    )
                },
                shape = RoundedCornerShape(18.dp),
                maxLines = 3
            )
            if (busy) {
                Button(onClick = onCancel) { Text("Stop") }
            } else {
                Button(
                    onClick = { val text = draft; draft = ""; onSend(text) },
                    enabled = modelReady && !waitingApproval && draft.isNotBlank()
                ) { Text("Send") }
            }
        }
    }
}

@Composable
private fun StatusCard(status: String, ready: Boolean) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).background(if (ready) Accent else Color(0xFFFFC66D), CircleShape))
                Text(
                    if (ready) "ON-DEVICE ENGINE READY" else "LOCAL MODEL REQUIRED",
                    color = if (ready) Accent else Color(0xFFFFD18A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Text(status, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun MemoryScreen(
    memories: List<MemoryRecord>,
    onSave: (String, String, String, String) -> Unit,
    onUpdate: (Long, String, String, String, String) -> Unit,
    onSearch: (String) -> Unit,
    onDelete: (Long) -> Unit
) {
    var category by remember { mutableStateOf("profile") }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Header("Personal knowledge", "Memory", "Stored privately on this device.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { expanded = true }) { Text(category) }
            androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                listOf("profile", "event", "project", "skill", "knowledge").forEach { item ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(item) },
                        onClick = { category = item; expanded = false }
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Text("Choose a memory category", color = Muted, fontSize = 11.sp)
        }
        OutlinedTextField(value = title, onValueChange = { title = it.take(120) }, modifier = Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true)
        OutlinedTextField(value = content, onValueChange = { content = it.take(8000) }, modifier = Modifier.fillMaxWidth(), label = { Text("What should Double remember?") }, minLines = 2, maxLines = 4)
        OutlinedTextField(value = tags, onValueChange = { tags = it.take(500) }, modifier = Modifier.fillMaxWidth(), label = { Text("Tags (optional)") }, singleLine = true)
        Button(
            onClick = {
                val id = editingId
                if (id == null) onSave(category, title, content, tags)
                else onUpdate(id, category, title, content, tags)
                editingId = null
                title = ""
                content = ""
                tags = ""
            },
            enabled = title.isNotBlank() && content.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (editingId == null) "Save memory" else "Update memory") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), label = { Text("Search memories") }, singleLine = true)
            Button(onClick = { onSearch(query) }) { Text("Search") }
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(memories) { memory ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(memory.category.uppercase() + " · " + memory.title, color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(memory.content, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
                        if (memory.tags.isNotBlank()) Text(memory.tags, color = Muted, fontSize = 11.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Button(onClick = {
                                editingId = memory.id
                                category = memory.category
                                title = memory.title
                                content = memory.content
                                tags = memory.tags
                            }) { Text("Edit") }
                            Spacer(Modifier.size(8.dp))
                            Button(onClick = {
                                onDelete(memory.id)
                                if (editingId == memory.id) editingId = null
                            }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentScreen(
    busy: Boolean,
    output: String,
    packageName: String,
    onPackageChange: (String) -> Unit,
    onDeviceCheck: () -> Unit,
    onPrepareOpenApp: () -> Unit,
    pending: PendingToolCall?,
    onApproval: (Boolean) -> Unit,
    audit: List<String>,
    availableTools: List<String>
) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Header("Task execution", "Agent", "Typed tools · default deny · approval before side effects")
        InfoCard("Registered capabilities", availableTools.joinToString(" · "))
        Button(onClick = onDeviceCheck, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Run device diagnostics")
        }
        OutlinedTextField(
            value = packageName,
            onValueChange = onPackageChange,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Android package name") },
            placeholder = { Text("com.android.settings") },
            singleLine = true
        )
        Button(onClick = onPrepareOpenApp, enabled = !busy && packageName.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text("Prepare app launch")
        }
        if (pending != null) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF332719)), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("APPROVAL REQUIRED", color = Color(0xFFFFD18A), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(pending.spec.name + " · " + pending.spec.risk.name, color = Color.White)
                    Text(pending.request.canonicalArguments, color = Muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onApproval(true) }, enabled = !busy) { Text("Approve") }
                        Button(onClick = { onApproval(false) }, enabled = !busy) { Text("Reject") }
                    }
                }
            }
        }
        InfoCard("Last result", output)
        Text("Tool audit", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(audit) { entry ->
                Text(entry, color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    model: ModelDescriptor?,
    status: String,
    busy: Boolean,
    onImport: () -> Unit,
    onExportMemory: (String) -> Unit,
    onImportMemory: (String) -> Unit,
    backupStatus: String,
    onDownload: () -> Unit
) {
    var backupDialog by remember { mutableStateOf<String?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var backupPasswordConfirm by remember { mutableStateOf("") }
    val passwordValid = backupPassword.length >= 12 && backupPassword.length <= 128 &&
        (backupDialog != "export" || backupPassword == backupPasswordConfirm)
    if (backupDialog != null) {
        val exporting = backupDialog == "export"
        AlertDialog(
            onDismissRequest = {
                backupDialog = null
                backupPassword = ""
                backupPasswordConfirm = ""
            },
            title = { Text(if (exporting) "Create portable backup" else "Restore portable backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This passphrase encrypts your memory backup. Keep it safe; it cannot be recovered if lost.")
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it.take(128) },
                        label = { Text("Backup passphrase") },
                        singleLine = true
                    )
                    if (exporting) {
                        OutlinedTextField(
                            value = backupPasswordConfirm,
                            onValueChange = { backupPasswordConfirm = it.take(128) },
                            label = { Text("Confirm passphrase") },
                            singleLine = true
                        )
                    }
                    Text(
                        if (backupPassword.length < 12) "Use at least 12 characters."
                        else if (exporting && backupPassword != backupPasswordConfirm) "Passphrases do not match."
                        else "AES-256-GCM ? PBKDF2-HMAC-SHA256 ? 310,000 iterations",
                        color = Muted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = passwordValid,
                    onClick = {
                        if (exporting) onExportMemory(backupPassword) else onImportMemory(backupPassword)
                        backupDialog = null
                        backupPassword = ""
                        backupPasswordConfirm = ""
                    }
                ) { Text(if (exporting) "Choose save location" else "Choose backup file") }
            },
            dismissButton = {
                TextButton(onClick = {
                    backupDialog = null
                    backupPassword = ""
                    backupPasswordConfirm = ""
                }) { Text("Cancel") }
            }
        )
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("System configuration", "Settings", "Local-first. Network access is not declared.")
        InfoCard("Local AI runtime", "llama.cpp CPU engine - Android arm64-v8a")
        InfoCard("Selected model", model?.displayName ?: "No GGUF model imported")
        InfoCard("Model status", status)
        Button(onClick = onDownload, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Download Qwen3.5-4B Q4_K_M (~3.03 GB)")
        }
        Button(onClick = onImport, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (model == null) "Import GGUF model" else "Replace local model")
        }
        Text("Download opens the browser. Double itself has no network permission.", color = Muted, fontSize = 11.sp)
        InfoCard("Encrypted memory backup", backupStatus)
        Button(onClick = { backupDialog = "export" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Export portable encrypted backup")
        }
        Button(onClick = { backupDialog = "import" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Restore backup on this or another phone")
        }
        Text("Backups are encrypted with a passphrase you choose, not a phone-bound key. Use the same passphrase on the new phone. Keep it private; Double cannot recover it.", color = Muted, fontSize = 11.sp)
        InfoCard("Voice", "Offline speech recognition and Thai speech output are not connected.")
        InfoCard("Workspace", "Linux environment is planned after isolation testing.")
        InfoCard("Privacy", "No INTERNET permission in this build. Model files are copied into app-private storage.")
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}
