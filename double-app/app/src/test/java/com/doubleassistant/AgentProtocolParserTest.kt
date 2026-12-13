package com.doubleassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentProtocolParserTest {
    private val parser = AgentProtocolParser(setOf("read_workspace", "remember_fact"))

    @Test
    fun parsesValidToolRequest() {
        val output = parser.parse(
            """{"version":1,"kind":"tool_call","call_id":"call_01","tool":"read_workspace","arguments":{"path":"notes/today.txt"}}"""
        )
        assertTrue(output is ModelOutput.ToolRequest)
        val call = (output as ModelOutput.ToolRequest).call
        assertEquals("read_workspace", call.tool)
        assertEquals("notes/today.txt", call.arguments["path"]?.toString()?.trim('"'))
    }

    @Test
    fun plainTextRemainsUserText() {
        assertEquals(ModelOutput.UserText("สวัสดี"), parser.parse("  สวัสดี  "))
    }

    @Test
    fun rejectsUnregisteredTool() {
        val error = runCatching {
            parser.parse("""{"version":1,"kind":"tool_call","call_id":"x","tool":"delete_everything","arguments":{}}""")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun rejectsUnknownFields() {
        val error = runCatching {
            parser.parse("""{"version":1,"kind":"tool_call","call_id":"x","tool":"read_workspace","arguments":{},"shell":"rm -rf /"}""")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun rejectsUnsupportedVersion() {
        val error = runCatching {
            parser.parse("""{"version":2,"kind":"tool_call","call_id":"x","tool":"read_workspace","arguments":{}}""")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun rejectsOversizedOutput() {
        val limited = AgentProtocolParser(setOf("read_workspace"), maxEnvelopeChars = 256)
        val error = runCatching { limited.parse("x".repeat(257)) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun rejectsMalformedJsonInsteadOfGuessing() {
        val error = runCatching {
            parser.parse("""{"version":1,"kind":"tool_call","call_id":"x","tool":"read_workspace","arguments":""")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
    @Test
    fun rejectsNonStringToolName() {
        val error = runCatching {
            parser.parse("""{"version":1,"kind":"tool_call","call_id":"x","tool":{"name":"read_workspace"},"arguments":{}}""")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun rejectsNonNumericVersion() {
        val error = runCatching {
            parser.parse("""{"version":"1","kind":"tool_call","call_id":"x","tool":"read_workspace","arguments":{}}""")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

}
