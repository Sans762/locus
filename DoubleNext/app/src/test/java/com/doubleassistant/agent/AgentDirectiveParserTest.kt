package com.doubleassistant.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class AgentDirectiveParserTest {
    private val parser = AgentDirectiveParser()

    @Test fun parsesDeviceStatusCall() {
        val call = parser.parse("""<double_tool>{"name":"device.status","arguments":{}}</double_tool>""")
        assertEquals("device.status", call?.name)
        assertEquals("{}", call?.argumentsJson)
    }

    @Test fun parsesMemorySearchCall() {
        val call = parser.parse("""<double_tool>{"name":"memory.search","arguments":{"query":"laptop"}}</double_tool>""")
        assertEquals("memory.search", call?.name)
        assertEquals("""{"query":"laptop"}""", call?.argumentsJson)
    }

    @Test fun normalAssistantTextIsNotAToolCall() {
        assertNull(parser.parse("Hello."))
    }

    @Test fun rejectsTextAroundToolMarker() {
        assertThrows(IllegalArgumentException::class.java) {
            parser.parse("""I will check. <double_tool>{"name":"device.status","arguments":{}}</double_tool>""")
        }
    }

    @Test fun rejectsMultipleToolCalls() {
        assertThrows(IllegalArgumentException::class.java) {
            parser.parse("""<double_tool>{"name":"device.status","arguments":{}}</double_tool><double_tool>{"name":"device.status","arguments":{}}</double_tool>""")
        }
    }
}
