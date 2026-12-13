package com.doubleassistant.agent

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {
    private var now = 20_000L
    private val clock = Clock { now }
    private val policy = ApprovalPolicy(clock)

    @Test fun readOnlyToolRunsWithoutApproval() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("device.status", RiskLevel.READ_ONLY, false)) {
                calls++
                """{"status":"ok"}"""
            }
        }
        val result = AgentExecutor(registry, policy, clock).execute(ToolCall("device.status", "{}"))
        assertTrue(result is AgentOutcome.Completed)
        assertEquals(1, calls)
    }

    @Test fun sideEffectWaitsForApproval() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("notes.create", RiskLevel.REVERSIBLE_WRITE, true)) {
                calls++
                "created"
            }
        }
        val executor = AgentExecutor(registry, policy, clock)
        val first = executor.execute(ToolCall("notes.create", """{"title":"A"}"""))
        assertTrue(first is AgentOutcome.NeedsApproval)
        assertEquals(0, calls)
        val pending = (first as AgentOutcome.NeedsApproval).pending
        val approved = executor.approve(pending, true)
        assertTrue(approved is AgentOutcome.Completed)
        assertEquals(1, calls)
    }

    @Test fun rejectedApprovalNeverRuns() = runBlocking {
        var calls = 0
        val registry = ToolRegistry().apply {
            register(ToolSpec("files.delete", RiskLevel.DESTRUCTIVE, true)) {
                calls++
                "deleted"
            }
        }
        val executor = AgentExecutor(registry, policy, clock)
        val first = executor.execute(ToolCall("files.delete", """{"path":"x"}""")) as AgentOutcome.NeedsApproval
        val result = executor.approve(first.pending, false)
        assertTrue(result is AgentOutcome.Rejected)
        assertEquals(0, calls)
    }

    @Test fun unknownToolsAreRejected() = runBlocking {
        val executor = AgentExecutor(ToolRegistry(), policy, clock)
        val result = executor.execute(ToolCall("shell.exec", """{"command":"whoami"}"""))
        assertTrue(result is AgentOutcome.Rejected)
    }

    @Test fun malformedArgumentsAreRejected() = runBlocking {
        val registry = ToolRegistry().apply {
            register(ToolSpec("device.status", RiskLevel.READ_ONLY, false)) { "ok" }
        }
        val result = AgentExecutor(registry, policy, clock).execute(ToolCall("device.status", "[]"))
        assertTrue(result is AgentOutcome.Rejected)
    }

    @Test fun timedOutToolIsStopped() = runBlocking {
        val registry = ToolRegistry().apply {
            register(ToolSpec("device.slow", RiskLevel.READ_ONLY, false, timeoutMillis = 100)) {
                delay(500)
                "late"
            }
        }
        val result = AgentExecutor(registry, policy, clock).execute(ToolCall("device.slow", "{}"))
        assertTrue(result is AgentOutcome.Failed)
    }
}
