package com.doubleassistant.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelFilePolicyTest {
    @Test fun acceptsUppercaseGgufExtension() {
        assertTrue(ModelFilePolicy.isSupportedFile("Qwen-4B.GGUF"))
    }

    @Test fun rejectsOtherExtensions() {
        assertFalse(ModelFilePolicy.isSupportedFile("model.bin"))
    }

    @Test fun acceptsUnknownProviderSizeButRejectsOversizedFiles() {
        ModelFilePolicy.requireReportedSize(-1)
        ModelFilePolicy.requireReportedSize(1024)
        assertThrows<IllegalArgumentException> {
            ModelFilePolicy.requireReportedSize(ModelFilePolicy.MAX_MODEL_BYTES + 1)
        }
    }

    @Test fun pinsOfficialQwenChecksum() {
        assertTrue(ModelFilePolicy.expectedSha256For("Qwen3.5-4B-Q4_K_M.gguf") == ModelFilePolicy.QWEN35_4B_Q4KM_SHA256)
        assertTrue(ModelFilePolicy.expectedSha256For("another-model.gguf") == null)
    }

    @Test fun rejectsEmptyCopiedFiles() {
        assertThrows<IllegalArgumentException> { ModelFilePolicy.requireCopiedSize(0) }
    }

    private inline fun <reified T : Throwable> assertThrows(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected " + T::class.java.simpleName)
        } catch (error: Throwable) {
            if (error !is T) throw error
        }
    }
}

