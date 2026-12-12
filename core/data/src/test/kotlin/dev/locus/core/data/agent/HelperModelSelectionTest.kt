package dev.locus.core.data.agent

import dev.locus.core.model.ApiFormat
import dev.locus.core.model.AppSettings
import dev.locus.core.model.ProviderConfig
import dev.locus.core.testing.TestGraph
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Double's helper calls must use the same local runtime as the main agent, never a saved cloud helper. */
class HelperModelSelectionTest {
    private val remote = ProviderConfig("remote", "Hosted provider", ApiFormat.OPENAI_CHAT, "https://api.example.com/v1", "paid-model")
    private val local = ProviderConfig("local", "On this phone", ApiFormat.ON_DEVICE, "", "gemma-4-e4b", requiresKey = false)

    @Test
    fun `helper side jobs use local model even when cloud helper settings exist`() = runTest {
        val s = AppSettings(
            providers = listOf(remote, local),
            defaultProviderId = remote.id,
            helperProviderId = remote.id,
            helperModel = remote.model,
        )
        val g = TestGraph(backgroundScope, s)
        val helper = g.helper.providerFor(remote)
        assertEquals(local.id, helper?.id)
        assertEquals(local.model, helper?.model)
        assertEquals(ApiFormat.ON_DEVICE, helper?.format)
    }

    @Test
    fun `no local provider means no helper request rather than a paid fallback`() = runTest {
        val g = TestGraph(backgroundScope, AppSettings(providers = listOf(remote), defaultProviderId = remote.id))
        assertNull(g.helper.providerFor(remote))
    }

    @Test
    fun `a local chat uses its local provider for helper work`() = runTest {
        val g = TestGraph(backgroundScope, AppSettings(providers = listOf(local), defaultProviderId = local.id))
        val helper = g.helper.providerFor(local)
        assertEquals(local.id, helper?.id)
        assertEquals(local.model, helper?.model)
    }
}
