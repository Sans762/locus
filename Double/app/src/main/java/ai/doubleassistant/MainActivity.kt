package ai.doubleassistant
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.doubleassistant.ai.LocalLlmRuntime
import ai.doubleassistant.ai.LocalModel
import kotlinx.coroutines.launch
import java.io.File
class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setContent { DoubleScreen(this) }
 }
}
@Composable
private fun DoubleScreen(context: Context) {
 val scope = rememberCoroutineScope()
 val runtime = remember { LocalLlmRuntime(LocalModel.file(context).absolutePath) }
 var installed by remember { mutableStateOf(LocalModel.isInstalled(context)) }
 var busy by remember { mutableStateOf(false) }
 var prompt by remember { mutableStateOf("") }
 var status by remember { mutableStateOf(if (installed) "พบโมเดลในเครื่อง" else "ยังไม่ได้ติดตั้งโมเดล") }
 var downloadId by remember { mutableStateOf<Long?>(null) }
 val messages = remember { mutableStateListOf<Pair<String, Boolean>>() }
 DisposableEffect(Unit) { onDispose { runtime.close() } }
 LaunchedEffect(downloadId) {
  val id = downloadId ?: return@LaunchedEffect
  val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
  while (true) {
   val cursor = manager.query(DownloadManager.Query().setFilterById(id))
   val done = cursor?.use {
    if (!it.moveToFirst()) false else {
     when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
      DownloadManager.STATUS_SUCCESSFUL -> { installed = LocalModel.isInstalled(context); status = if (installed) "ดาวน์โหลดเสร็จ" else "ไฟล์โมเดลไม่สมบูรณ์"; busy = false; true }
      DownloadManager.STATUS_FAILED -> { status = "ดาวน์โหลดไม่สำเร็จ"; busy = false; true }
      else -> false
     }
    }
   } ?: false
   if (done) break
   kotlinx.coroutines.delay(1200)
  }
 }
 MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF73E0C1), background = Color(0xFF080D12), surface = Color(0xFF111A22))) {
  Column(Modifier.fillMaxSize().background(Color(0xFF080D12)).padding(18.dp)) {
   Text("DOUBLE", color = Color(0xFF73E0C1), fontSize = 25.sp)
   Text("LOCAL AI • ANDROID", color = Color.LightGray, fontSize = 11.sp)
   Spacer(Modifier.height(18.dp))
   Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF111A22))) {
    Column(Modifier.padding(14.dp)) {
     Text("สมอง AI บนอุปกรณ์", color = Color.White)
     Text("Gemma 4 E2B • CPU • ไม่ส่งข้อความขึ้นคลาวด์", color = Color.LightGray, fontSize = 12.sp)
     Spacer(Modifier.height(8.dp))
     Text(status, color = Color(0xFF73E0C1), fontSize = 12.sp)
     if (!installed) Button(enabled = !busy, onClick = {
      File(context.filesDir, "models").mkdirs()
      val dest = LocalModel.file(context)
      val req = DownloadManager.Request(Uri.parse(LocalModel.MODEL_URL))
       .setTitle("Double AI model").setDescription("ดาวน์โหลดโมเดลสำหรับประมวลผลในเครื่อง")
       .setAllowedOverMetered(false).setAllowedOverRoaming(false)
       .setDestinationUri(Uri.fromFile(dest))
      downloadId = (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
      busy = true; status = "กำลังดาวน์โหลดผ่าน Wi-Fi เท่านั้น"
     }) { Text("ดาวน์โหลดโมเดล (ประมาณ 2.6 GB)") }
    }
   }
   Spacer(Modifier.height(12.dp))
   LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    itemsIndexed(messages) { _, item ->
     Card(colors = CardDefaults.cardColors(containerColor = if (item.second) Color(0xFF18352F) else Color(0xFF111A22))) {
      Text(item.first, Modifier.padding(12.dp), color = Color.White)
     }
    }
   }
   Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    BasicTextField(prompt, { prompt = it }, Modifier.weight(1f).background(Color(0xFF18232D), RoundedCornerShape(12.dp)).padding(14.dp),
     textStyle = TextStyle(color = Color.White), decorationBox = { inner ->
      if (prompt.isEmpty()) Text("พิมพ์ข้อความถึง Double…", color = Color.Gray)
      inner()
     })
    Button(enabled = !busy && installed && prompt.isNotBlank(), onClick = {
     val text = prompt.trim(); prompt = ""; messages.add(text to true); busy = true
     scope.launch {
      try {
       runtime.initialize()
       val answer = StringBuilder()
       runtime.reply(text).collect { token ->
        answer.append(token)
        if (messages.lastOrNull()?.second == false) messages.removeAt(messages.lastIndex)
        messages.add(answer.toString() to false)
       }
       status = "ประมวลผลในเครื่อง"
      } catch (e: Exception) {
       messages.add(("ผิดพลาด: " + (e.message ?: "ไม่ทราบสาเหตุ")) to false)
       status = "โหลดโมเดลไม่สำเร็จ"
      } finally { busy = false }
     }
    }) { Text("ส่ง") }
   }
   if (busy) Text("กำลังทำงาน…", color = Color(0xFF73E0C1), fontSize = 12.sp)
  }
 }
}
