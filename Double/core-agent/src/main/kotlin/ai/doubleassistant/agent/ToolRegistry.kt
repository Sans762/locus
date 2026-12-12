package ai.doubleassistant.agent

class ToolRegistry(tools: Collection<AgentTool>) {
    private val byName: Map<String, AgentTool>

    init {
        require(tools.all { it.name.isNotBlank() }) { "Tool names cannot be blank" }
        require(tools.map { it.name }.distinct().size == tools.size) { "Tool names must be unique" }
        byName = tools.associateBy { it.name }
    }

    operator fun get(name: String): AgentTool? = byName[name]

    fun names(): Set<String> = byName.keys
}
