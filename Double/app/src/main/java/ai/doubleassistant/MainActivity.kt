package ai.doubleassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.Button
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DoubleHome() }
    }
}

@Composable
private fun DoubleHome() {
    var prompt by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("เครื่องพร้อม — ยังไม่ได้ติดตั้งโมเดล AI") }
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B1118)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("DOUBLE", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF8BE9D1))
                Text("ผู้ช่วย AI ส่วนตัวบนอุปกรณ์", color = Color.White)
                Text(status, color = Color(0xFFB8C7D4))
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .background(Color(0xFF121D27), RoundedCornerShape(18.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("พื้นที่สนทนา", color = Color.White)
                    Text("รุ่นเริ่มต้นนี้ยังไม่เชื่อมโมเดล จึงจะไม่แสดงคำตอบจำลองหรือแอบส่งข้อมูลออกอินเทอร์เน็ต", color = Color(0xFFB8C7D4))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("พิมพ์สิ่งที่ต้องการให้ Double ทำ") },
                        singleLine = true,
                    )
                    Button(onClick = { status = if (prompt.isBlank()) "กรุณาพิมพ์คำสั่ง" else "ยังไม่พร้อม: ต้องติดตั้งและตรวจสอบโมเดลในขั้นถัดไป" }) {
                        Text("ส่ง")
                    }
                }
            }
        }
    }
}
