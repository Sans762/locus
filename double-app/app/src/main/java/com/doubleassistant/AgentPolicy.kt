package com.doubleassistant

import java.io.File

enum class AgentCapability {
    READ_WORKSPACE,
    WRITE_WORKSPACE,
    EXECUTE_SHELL,
    BROWSE_WEB,
    CONTROL_APP
}

enum class PolicyDecision {
    ALLOW,
    REQUIRE_USER_APPROVAL,
    DENY
}

data class AgentAction(
    val capability: AgentCapability,
    val resource: String
)

/**
 * Default-deny boundary for the future agent executor.
 * This class only decides policy; it does not execute commands or access apps.
 */
class AgentPolicy(workspaceDirectory: File) {
    private val workspace = workspaceDirectory.canonicalFile

    fun evaluate(action: AgentAction): PolicyDecision {
        return when (action.capability) {
            AgentCapability.READ_WORKSPACE ->
                if (isInsideWorkspace(action.resource)) PolicyDecision.ALLOW else PolicyDecision.DENY

            AgentCapability.WRITE_WORKSPACE ->
                if (isInsideWorkspace(action.resource)) PolicyDecision.REQUIRE_USER_APPROVAL else PolicyDecision.DENY

            AgentCapability.EXECUTE_SHELL ->
                if (isForbiddenCommand(action.resource)) PolicyDecision.DENY
                else PolicyDecision.REQUIRE_USER_APPROVAL

            AgentCapability.BROWSE_WEB,
            AgentCapability.CONTROL_APP -> PolicyDecision.REQUIRE_USER_APPROVAL
        }
    }

    private fun isInsideWorkspace(relativePath: String): Boolean {
        if (relativePath.isBlank()) return false
        val candidate = runCatching { File(workspace, relativePath).canonicalFile }.getOrNull() ?: return false
        val root = workspace.path + File.separator
        return candidate.path == workspace.path || candidate.path.startsWith(root)
    }

    private fun isForbiddenCommand(command: String): Boolean {
        val normalized = command.lowercase()
        val forbiddenPatterns = listOf(
            Regex("""(^|[;&|]\\s*)(sudo|su)\\b"""),
            Regex("""\\brm\\s+(-[^\\s]*r[^\\s]*\\s+)?(/|~)(\\s|$)"""),
            Regex("""\\b(mkfs|dd|shutdown|reboot|wipefs|fastboot)\\b"""),
            Regex("""\\b(factory\\s+reset|pm\\s+clear)\\b"""),
            Regex(""">\\s*/dev/""")
        )
        return forbiddenPatterns.any { it.containsMatchIn(normalized) }
    }
}
