package com.doubleassistant.agent

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import com.doubleassistant.storage.DoubleDatabase
import com.doubleassistant.agent.AgentAuditSink
import com.doubleassistant.agent.AgentExecutor
import com.doubleassistant.agent.ApprovalPolicy
import com.doubleassistant.agent.Clock
import com.doubleassistant.agent.RiskLevel
import com.doubleassistant.agent.ToolRegistry
import com.doubleassistant.agent.ToolSpec
import com.doubleassistant.agent.ToolHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONArray
import org.json.JSONObject

class AndroidToolProvider(context: Context, database: DoubleDatabase) {
    private val app = context.applicationContext
    private val registry = ToolRegistry()

    val executor: AgentExecutor

    init {
        registry.register(ToolSpec("device.status", RiskLevel.READ_ONLY, false)) {
            val battery = app.getSystemService(BatteryManager::class.java)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            JSONObject()
                .put("manufacturer", Build.MANUFACTURER)
                .put("model", Build.MODEL)
                .put("android_release", Build.VERSION.RELEASE)
                .put("sdk", Build.VERSION.SDK_INT)
                .put("battery_percent", battery)
                .toString()
        }

        registry.register(ToolSpec("memory.search", RiskLevel.READ_ONLY, false)) { args ->
            val query = args["query"]?.jsonPrimitive?.contentOrNull ?: ""
            val results = withContext(Dispatchers.IO) { database.searchMemories(query, 10) }
            val json = JSONArray()
            results.forEach { memory ->
                json.put(
                    JSONObject()
                        .put("category", memory.category)
                        .put("title", memory.title)
                        .put("content", memory.content)
                        .put("tags", memory.tags)
                )
            }
            json.toString()
        }

        registry.register(ToolSpec("app.open", RiskLevel.EXTERNAL_ACTION, true)) { args ->
            val packageName = args["package"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalArgumentException("A package name is required.")
            require(packageName.matches(Regex("[A-Za-z0-9_.]{3,200}"))) {
                "Invalid Android package name."
            }
            val launchIntent = app.packageManager.getLaunchIntentForPackage(packageName)
                ?: throw IllegalArgumentException("No launchable app found for that package.")
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(launchIntent)
            "Opened " + packageName
        }
        executor = AgentExecutor(
            registry = registry,
            approvalPolicy = ApprovalPolicy(Clock { System.currentTimeMillis() }),
            clock = Clock { System.currentTimeMillis() },
            audit = AgentAuditSink { event -> database.recordAudit(event) }
        )
    }

    fun availableTools(): List<ToolSpec> = registry.specs()
}
