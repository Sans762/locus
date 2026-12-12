package com.doubleassistant

import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class AgentPolicyTest {
    private val root = kotlin.io.path.createTempDirectory("double-workspace-").toFile()
    private val policy = AgentPolicy(root)

    @After
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun readInsideWorkspaceIsAllowed() {
        assertEquals(
            PolicyDecision.ALLOW,
            policy.evaluate(AgentAction(AgentCapability.READ_WORKSPACE, "notes/today.txt"))
        )
    }

    @Test
    fun pathTraversalIsDenied() {
        assertEquals(
            PolicyDecision.DENY,
            policy.evaluate(AgentAction(AgentCapability.READ_WORKSPACE, "../private.txt"))
        )
    }

    @Test
    fun symbolicLinkToOutsideWorkspaceIsDenied() {
        val outside = kotlin.io.path.createTempDirectory("double-outside-").toFile()
        try {
            Files.createSymbolicLink(root.toPath().resolve("escape"), outside.toPath())
            assertEquals(
                PolicyDecision.DENY,
                policy.evaluate(AgentAction(AgentCapability.READ_WORKSPACE, "escape/private.txt"))
            )
        } finally {
            outside.deleteRecursively()
        }
    }

    @Test
    fun writesRequireApproval() {
        assertEquals(
            PolicyDecision.REQUIRE_USER_APPROVAL,
            policy.evaluate(AgentAction(AgentCapability.WRITE_WORKSPACE, "notes/today.txt"))
        )
    }

    @Test
    fun allShellCommandsAreDeniedUntilSandboxExists() {
        assertEquals(
            PolicyDecision.DENY,
            policy.evaluate(AgentAction(AgentCapability.EXECUTE_SHELL, "ls -la"))
        )
        assertEquals(
            PolicyDecision.DENY,
            policy.evaluate(AgentAction(AgentCapability.EXECUTE_SHELL, "rm -rf /"))
        )
    }

    @Test
    fun destructiveCommandsAreDenied() {
        assertEquals(
            PolicyDecision.DENY,
            policy.evaluate(AgentAction(AgentCapability.EXECUTE_SHELL, "rm -rf /"))
        )
        assertEquals(
            PolicyDecision.DENY,
            policy.evaluate(AgentAction(AgentCapability.EXECUTE_SHELL, "sudo reboot"))
        )
    }

    @Test
    fun appAndNetworkActionsRequireApproval() {
        assertEquals(
            PolicyDecision.REQUIRE_USER_APPROVAL,
            policy.evaluate(AgentAction(AgentCapability.BROWSE_WEB, "https://example.com"))
        )
        assertEquals(
            PolicyDecision.REQUIRE_USER_APPROVAL,
            policy.evaluate(AgentAction(AgentCapability.CONTROL_APP, "com.example.app"))
        )
    }
}
