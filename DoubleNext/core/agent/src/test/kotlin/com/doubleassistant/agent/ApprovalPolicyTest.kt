package com.doubleassistant.agent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApprovalPolicyTest {
    private var now = 10_000L
    private val policy = ApprovalPolicy(Clock { now })

    @Test fun sideEffectDeniedWithoutApproval() {
        val spec = ToolSpec("files.delete", RiskLevel.DESTRUCTIVE, true)
        val request = ApprovalRequest("files.delete", """{"path":"notes.txt"}""", "n1")
        assertFalse(policy.permits(spec, request, null))
    }

    @Test fun approvalIsBoundToExactArguments() {
        val spec = ToolSpec("files.write", RiskLevel.REVERSIBLE_WRITE, true)
        val request = ApprovalRequest("files.write", """{"path":"a.txt","text":"A"}""", "n2")
        val grant = policy.grant(request, 30_000)
        val changed = request.copy(canonicalArguments = """{"path":"a.txt","text":"B"}""")
        assertTrue(policy.permits(spec, request, grant))
        assertFalse(policy.permits(spec, changed, grant))
    }

    @Test fun approvalExpires() {
        val spec = ToolSpec("app.open", RiskLevel.EXTERNAL_ACTION, true)
        val request = ApprovalRequest("app.open", """{"package":"example.app"}""", "n3")
        val grant = policy.grant(request, 1_000)
        now += 1_001
        assertFalse(policy.permits(spec, request, grant))
    }

    @Test fun readOnlyToolNeedsNoApproval() {
        val spec = ToolSpec("device.status", RiskLevel.READ_ONLY, false)
        val request = ApprovalRequest("device.status", "{}", "n4")
        assertTrue(policy.permits(spec, request, null))
    }

    @Test fun digestIsFixedWidth() {
        val spec = ToolSpec("files.read", RiskLevel.DESTRUCTIVE, true)
        val request = ApprovalRequest("files.read", "payload", "n6")
        assertTrue(policy.grant(request, 30_000).argumentsDigest.length == 64)
    }

    @Test fun wrongToolCannotUseGrant() {
        val spec = ToolSpec("files.delete", RiskLevel.DESTRUCTIVE, true)
        val request = ApprovalRequest("files.delete", """{"path":"a"}""", "n5")
        val grant = policy.grant(request, 30_000)
        assertFalse(policy.permits(spec, request.copy(toolName = "files.read"), grant))
    }
}

