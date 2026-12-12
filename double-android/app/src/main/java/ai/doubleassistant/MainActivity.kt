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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF0B1020)
private val Panel = Color(0xFF151D31)
private val Mint = Color(0xFF75E0C1)
private val Muted = Color(0xFF9AA8BE)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DoubleApp() }
    }
}

@Composable
private fun DoubleApp() {
    var task by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Mint,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Spacer(Modifier.height(28.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DOUBLE", color = Mint, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                            Text("ผู้ช่วย AI ส่วนตัว", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("LOCAL FIRST", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("ระบบใหม่ • แยกจาก Locus", color = Muted, fontSize = 13.sp)
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.size(9.dp).background(Mint, CircleShape))
                                Text("  พร้อมตั้งค่าระบบในเครื่อง", color = Mint, fontWeight = FontWeight.SemiBold)
                            }
                            Text("Double จะใช้โมเดล AI ที่ติดตั้งบนโทรศัพท์ ไม่ส่งข้อความไปยัง API ของผู้ให้บริการ AI แบบเสียเงิน", fontSize = 14.sp, lineHeight = 21.sp)
                            Text("อินเทอร์เน็ตใช้สำหรับค้นคว้าและดาวน์โหลดโมเดลเท่านั้น", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
                item {
                    Text("เริ่มต้นใช้งาน", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("1  โมเดล AI ในเครื่อง", fontWeight = FontWeight.SemiBold)
                            Text("ยังไม่ได้เชื่อมต่อ inference engine — ขั้นต่อไปจะเพิ่ม runtime สำหรับรันโมเดลบนชิปของโทรศัพท์", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                            Text("2  ความจำระยะยาว", fontWeight = FontWeight.SemiBold)
                            Text("พื้นที่จัดเก็บความจำส่วนตัวจะอยู่ในเครื่องและออกแบบให้สำรอง/ย้ายเครื่องได้", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                            Text("3  Agent และเครื่องมือ", fontWeight = FontWeight.SemiBold)
                            Text("ระบบวางแผน เรียกใช้เครื่องมือ และตรวจสอบผล จะเชื่อมหลังจาก runtime ผ่านการทดสอบ", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                    }
                }
                item {
                    Text("มอบหมายงาน", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = task, onValueChange = { task = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("บอกเป้าหมายที่ต้องการให้ Double ทำ") },
                        minLines = 2, shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { submitted = task.isNotBlank() }, modifier = Modifier.fillMaxWidth(), enabled = task.isNotBlank()) {
                        Text("บันทึกเป้าหมายไว้ก่อน")
                    }
                    if (submitted) {
                        Text("บันทึกไว้ในหน้าจอนี้แล้ว — ยังไม่ส่งไปประมวลผล เพราะ local AI runtime ยังไม่พร้อม", color = Mint, fontSize = 12.sp)
                    }
                }
                item {
                    Text("ข้อกำหนดของ Double", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("• ไม่เรียก API AI แบบเสียเงิน\n• ไม่ใช้ cloud LLM เป็น fallback\n• ไม่เปิด Linux หรือบริการเบื้องหลังเอง\n• แสดงสถานะจริง ไม่สร้างผลลัพธ์จำลอง", color = Muted, fontSize = 13.sp, lineHeight = 22.sp)
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}
