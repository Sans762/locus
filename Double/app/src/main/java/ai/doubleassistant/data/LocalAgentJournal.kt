package ai.doubleassistant.data

import ai.doubleassistant.agent.ActionReceipt
import ai.doubleassistant.agent.AgentJournal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalAgentJournal(
    private val store: LocalChatStore,
) : AgentJournal {
    override suspend fun append(receipt: ActionReceipt) {
        withContext(Dispatchers.IO) {
            store.appendReceipt(receipt)
        }
    }
}
