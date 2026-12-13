package com.doubleassistant.agent

import com.doubleassistant.runtime.ChatGenerator
import com.doubleassistant.runtime.ChatTurn
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentChatCoordinatorTest {
    private var now = 50_000L
    private val clock = Clock { now }

    private class FakeGenerator(private val responses: MutableList<String>) : ChatGenerator {
        val prompts = mutableListOf<List<ChatTurn>>()
        override suspend fun generate(turns: List<ChatTurn>, maxTokens: Int): String {
            prompts += turns
            return responses.removeAt(0)
        }
    }

    @Test fun readOnlyToolExecutesThenModelWritesFinalAnswer() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("device.status", RiskLevel.READ_ONLY, false)) {
                calls++
                """{"battery":82}"""
            }
        }
        val generator = FakeGenerator(mutableListOf(
            """<double_tool>{"name":"device.status","arguments":{}}</double_tool>""",
            "Battery is at 82 percent."
        ))
        val executor = AgentExecutor(registry, ApprovalPolicy(clock), clock)
        val result = AgentChatCoordinator(generator, executor).respond(listOf(ChatTurn("user", "Check my battery.")))
        assertTrue(result is AgentChatResult.Answer)
        assertEquals("Battery is at 82 percent.", (result as AgentChatResult.Answer).text)
        assertEquals(1, calls)
        assertTrue(generator.prompts[1].last().role == "tool")
    }

    @Test fun sideEffectPausesUntilUserApproves() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("app.open", RiskLevel.EXTERNAL_ACTION, true)) {
                calls++
                "opened settings"
            }
        }
        val generator = FakeGenerator(mutableListOf(
            """<double_tool>{"name":"app.open","arguments":{"package":"com.android.settings"}}</double_tool>""",
            "Settings is now open."
        ))
        val coordinator = AgentChatCoordinator(generator, AgentExecutor(registry, ApprovalPolicy(clock), clock))
        val first = coordinator.respond(listOf(ChatTurn("user", "Open settings.")))
        assertTrue(first is AgentChatResult.ApprovalRequired)
        assertEquals(0, calls)
        val result = coordinator.resolveApproval((first as AgentChatResult.ApprovalRequired).pending, true)
        assertTrue(result is AgentChatResult.Answer)
        assertEquals(1, calls)
    }

    @Test fun rejectedSideEffectIsReportedBackToModel() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("app.open", RiskLevel.EXTERNAL_ACTION, true)) {
                calls++
                "opened"
            }
        }
        val generator = FakeGenerator(mutableListOf(
            """<double_tool>{"name":"app.open","arguments":{"package":"com.android.settings"}}</double_tool>""",
            "I did not open it because you rejected the request."
        ))
        val coordinator = AgentChatCoordinator(generator, AgentExecutor(registry, ApprovalPolicy(clock), clock))
        val first = coordinator.respond(listOf(ChatTurn("user", "Open settings."))) as AgentChatResult.ApprovalRequired
        val result = coordinator.resolveApproval(first.pending, false)
        assertTrue(result is AgentChatResult.Answer)
        assertEquals(0, calls)
        assertTrue(generator.prompts[1].last().content.contains("User rejected"))
    }

    @Test fun approvalRoundsCountTowardGlobalToolLimit() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("app.open", RiskLevel.EXTERNAL_ACTION, true)) {
                calls++
                "opened"
            }
        }
        val toolCall = """<double_tool>{"name":"app.open","arguments":{"package":"com.android.settings"}}</double_tool>"""
        val generator = FakeGenerator(mutableListOf(toolCall, toolCall, toolCall))
        val coordinator = AgentChatCoordinator(generator, AgentExecutor(registry, ApprovalPolicy(clock), clock))
        val first = coordinator.respond(listOf(ChatTurn("user", "Open settings."))) as AgentChatResult.ApprovalRequired
        val second = coordinator.resolveApproval(first.pending, true) as AgentChatResult.ApprovalRequired
        val third = coordinator.resolveApproval(second.pending, true) as AgentChatResult.ApprovalRequired
        val final = coordinator.resolveApproval(third.pending, true)
        assertTrue(final is AgentChatResult.Answer)
        assertEquals(3, calls)
        assertEquals("I stopped because this task reached the tool-call limit.", (final as AgentChatResult.Answer).text)
    }
    @Test fun toolLoopIsBounded() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("device.status", RiskLevel.READ_ONLY, false)) {
                calls++
                "ok"
            }
        }
        val toolCall = """<double_tool>{"name":"device.status","arguments":{}}</double_tool>"""
        val generator = FakeGenerator(mutableListOf(toolCall, toolCall, toolCall))
        val result = AgentChatCoordinator(generator, AgentExecutor(registry, ApprovalPolicy(clock), clock))
            .respond(listOf(ChatTurn("user", "Check repeatedly.")))
        assertTrue(result is AgentChatResult.Answer)
        assertEquals(3, calls)
        assertEquals("I stopped because this task reached the tool-call limit.", (result as AgentChatResult.Answer).text)
    }
}

