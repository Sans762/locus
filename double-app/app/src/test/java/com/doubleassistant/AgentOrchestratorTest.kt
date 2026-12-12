package com.doubleassistant

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentOrchestratorTest {
    private fun tool(
        needsApproval: Boolean = false,
        onExecute: () -> Unit = {}
    ) = object : AgentTool {
        override val name = "read_workspace"
        override val requiresApproval = needsApproval
        override suspend fun execute(arguments: JsonObject): AgentToolResult {
            onExecute()
            return AgentToolResult(true, "file contents")
        }
    }

    private fun toolCall(id: String = "c1") =
        """{"version":1,"kind":"tool_call","call_id":"$id","tool":"read_workspace","arguments":{"path":"notes/a.txt"}}"""

    @Test
    fun executesRegisteredToolThenReturnsModelAnswer() = runBlocking {
        var executed = 0
        val replies = ArrayDeque(listOf(toolCall(), "อ่านไฟล์เรียบร้อย"))
        val orchestrator = AgentOrchestrator(
            model = object : AgentModelGateway {
                override suspend fun generate(messages: List<AgentMessage>) = replies.removeFirst()
            },
            tools = listOf(tool { executed++ }),
            parser = AgentProtocolParser(setOf("read_workspace")),
            approval = AgentApprovalGate { _, _ -> true }
        )

        val result = orchestrator.run("อ่านไฟล์ให้หน่อย")

        assertEquals(1, executed)
        assertEquals(AgentRunResult.Completed("อ่านไฟล์เรียบร้อย", 1), result)
    }

    @Test
    fun deniedApprovalPreventsToolExecution() = runBlocking {
        var executed = false
        val orchestrator = AgentOrchestrator(
            model = object : AgentModelGateway {
                override suspend fun generate(messages: List<AgentMessage>) = toolCall()
            },
            tools = listOf(tool(needsApproval = true) { executed = true }),
            parser = AgentProtocolParser(setOf("read_workspace")),
            approval = AgentApprovalGate { _, _ -> false }
        )

        val result = orchestrator.run("อ่านไฟล์")

        assertTrue(result is AgentRunResult.Blocked)
        assertEquals(false, executed)
    }

    @Test
    fun duplicateToolCallsAreBlocked() = runBlocking {
        var executed = 0
        val replies = ArrayDeque(listOf(toolCall("first"), toolCall("second")))
        val orchestrator = AgentOrchestrator(
            model = object : AgentModelGateway {
                override suspend fun generate(messages: List<AgentMessage>) = replies.removeFirst()
            },
            tools = listOf(tool { executed++ }),
            parser = AgentProtocolParser(setOf("read_workspace")),
            approval = AgentApprovalGate { _, _ -> true }
        )

        val result = orchestrator.run("อ่านไฟล์")

        assertTrue(result is AgentRunResult.Blocked)
        assertEquals(1, executed)
    }

    @Test
    fun maxRoundBudgetStopsAnEndlessToolLoop() = runBlocking {
        var executed = 0
        val orchestrator = AgentOrchestrator(
            model = object : AgentModelGateway {
                override suspend fun generate(messages: List<AgentMessage>) = toolCall()
            },
            tools = listOf(tool { executed++ }),
            parser = AgentProtocolParser(setOf("read_workspace")),
            approval = AgentApprovalGate { _, _ -> true },
            maxRounds = 1
        )

        val result = orchestrator.run("อ่านไฟล์")

        assertTrue(result is AgentRunResult.Blocked)
        assertEquals(1, executed)
    }

    @Test
    fun malformedModelOutputNeverExecutesTools() = runBlocking {
        var executed = false
        val orchestrator = AgentOrchestrator(
            model = object : AgentModelGateway {
                override suspend fun generate(messages: List<AgentMessage>) = """{"kind":"tool_call","tool":"read_workspace"}"""
            },
            tools = listOf(tool { executed = true }),
            parser = AgentProtocolParser(setOf("read_workspace")),
            approval = AgentApprovalGate { _, _ -> true }
        )

        val result = orchestrator.run("ทำงาน")

        assertTrue(result is AgentRunResult.Failed)
        assertEquals(false, executed)
    }
}

    @Test
    fun timeoutCancelsSlowModel() = runBlocking {
        var cancelled = false
        val orchestrator = AgentOrchestrator(
            model = object : AgentModelGateway {
                override suspend fun generate(messages: List<AgentMessage>): String {
                    try {
                        delay(500)
                        return "ไม่ควรตอบทัน"
                    } finally {
                        cancelled = true
                    }
                }
            },
            tools = emptyList(),
            parser = AgentProtocolParser(emptySet()),
            approval = AgentApprovalGate { _, _ -> true },
            maxRunMillis = 50
        )

        val result = orchestrator.run("ทำงาน")

        assertTrue(result is AgentRunResult.Blocked)
        assertTrue(cancelled)
    }

