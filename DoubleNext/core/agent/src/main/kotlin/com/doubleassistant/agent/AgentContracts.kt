package com.doubleassistant.agent

import java.security.MessageDigest

enum class RiskLevel { READ_ONLY, REVERSIBLE_WRITE, EXTERNAL_ACTION, DESTRUCTIVE }

data class ToolSpec(
    val name: String,
    val risk: RiskLevel,
    val requiresApproval: Boolean,
    val maxInputChars: Int = 4_096,
    val timeoutMillis: Long = 10_000
) {
    init {
        require(name.matches(Regex("[a-z][a-z0-9_.-]{1,63}")))
        require(maxInputChars in 1..16_384)
        require(timeoutMillis in 100..120_000)
        require(risk == RiskLevel.READ_ONLY || requiresApproval)
    }
}

data class ApprovalRequest(val toolName: String, val canonicalArguments: String, val nonce: String)
data class ApprovalGrant(val toolName: String, val argumentsDigest: String, val nonce: String, val expiresAtEpochMillis: Long)
fun interface Clock { fun nowMillis(): Long }

class ApprovalPolicy(private val clock: Clock) {
    fun grant(request: ApprovalRequest, lifetimeMillis: Long): ApprovalGrant {
        require(request.toolName.isNotBlank() && request.nonce.isNotBlank())
        require(lifetimeMillis in 1_000..120_000)
        return ApprovalGrant(request.toolName, request.canonicalArguments.sha256(), request.nonce, clock.nowMillis() + lifetimeMillis)
    }

    fun permits(spec: ToolSpec, request: ApprovalRequest, grant: ApprovalGrant?): Boolean {
        if (request.toolName != spec.name || request.canonicalArguments.length > spec.maxInputChars) return false
        if (!spec.requiresApproval) return spec.risk == RiskLevel.READ_ONLY
        if (grant == null) return false
        return grant.toolName == request.toolName &&
            grant.argumentsDigest == request.canonicalArguments.sha256() &&
            grant.nonce == request.nonce &&
            grant.expiresAtEpochMillis > clock.nowMillis()
    }
}

private fun String.sha256(): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
}


