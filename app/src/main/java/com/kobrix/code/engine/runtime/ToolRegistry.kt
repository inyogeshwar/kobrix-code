package com.kobrix.code.engine.runtime

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.concurrent.ConcurrentHashMap

enum class ToolCategory {
    FILESYSTEM,
    TERMINAL,
    CODE_INTEL,
    GIT,
    BROWSER,
    BUILD_TEST,
    ORCHESTRATION,
    SKILLS,
    MCP,
    CONTEXT,
    PLANNING,
    INTERACTION,
    OBSERVABILITY,
    SPECIALIZED
}

enum class ToolProviderKind {
    NATIVE,
    EXTERNAL,
    MCP,
    SKILL,
    SUBAGENT,
    INTERNAL
}

enum class PermissionLevel(val rank: Int) {
    READ_ONLY(0),
    WORKSPACE_WRITE(1),
    COMMAND_EXECUTION(2),
    NETWORK_ACCESS(3),
    ELEVATED_ACCESS(4)
}

@Serializable
data class ParamSpec(
    val name: String,
    val type: String, // "string" | "integer" | "number" | "boolean" | "object" | "array"
    val description: String,
    val required: Boolean = false
)

@Serializable
data class RetryPolicy(
    val maxRetries: Int = 1,
    val initialBackoffMs: Long = 250L,
    val retryableCategories: Set<String> = setOf("TIMEOUT", "NETWORK", "PROVIDER_ERROR", "MCP_DISCONNECTED")
)

data class ToolDescriptor(
    val id: String,
    val description: String,
    val category: ToolCategory,
    val providerKind: ToolProviderKind = ToolProviderKind.NATIVE,
    val permissionLevel: PermissionLevel = PermissionLevel.READ_ONLY,
    val version: String = "1.0.0",
    val parameters: List<ParamSpec> = emptyList(),
    val timeoutMs: Long = 90_000L,
    val retryPolicy: RetryPolicy = RetryPolicy(),
    val dependencies: List<String> = emptyList(),
    val aliases: List<String> = emptyList(),
    val availableCheck: () -> Boolean = { true }
)

data class ValidationResult(
    val valid: Boolean,
    val errors: List<String> = emptyList()
)

/**
 * Centralized, extensible Tool Registry for Kobrix Code's autonomous runtime.
 *
 * Guarantees:
 * - Unique normalized tool IDs with alias resolution (e.g., `bash` -> `run_shell`, `read` -> `read_file`).
 * - Strict required/type argument validation before dispatch.
 * - Availability filtering so unavailable tools are never exposed to the model as executable.
 * - Separation of Native, External, MCP, Skill, Subagent, and Internal operations.
 */
class ToolRegistry {

    private val descriptors = ConcurrentHashMap<String, ToolDescriptor>()
    private val aliasMap = ConcurrentHashMap<String, String>()

    fun register(descriptor: ToolDescriptor) {
        val canonicalId = normalizeName(descriptor.id)
        require(canonicalId.isNotBlank()) { "Tool id cannot be blank" }
        val normalized = descriptor.copy(id = canonicalId)
        descriptors[canonicalId] = normalized
        aliasMap[canonicalId] = canonicalId
        normalized.aliases.forEach { alias ->
            val key = normalizeName(alias)
            if (key.isNotBlank()) aliasMap[key] = canonicalId
        }
    }

    fun unregister(id: String): Boolean {
        val key = normalizeName(id)
        val removed = descriptors.remove(key) ?: return false
        aliasMap.remove(key)
        removed.aliases.forEach { alias ->
            val ak = normalizeName(alias)
            if (aliasMap[ak] == key) aliasMap.remove(ak)
        }
        return true
    }

    fun resolve(nameOrAlias: String): ToolDescriptor? {
        val canonical = aliasMap[normalizeName(nameOrAlias)] ?: return null
        return descriptors[canonical]
    }

    fun isAvailable(nameOrAlias: String): Boolean {
        val tool = resolve(nameOrAlias) ?: return false
        return runCatching { tool.availableCheck() }.getOrDefault(false) &&
            tool.dependencies.all { dep -> isAvailable(dep) }
    }

    fun listAll(): List<ToolDescriptor> = descriptors.values.sortedBy { it.id }

    /**
     * Returns only executable, dependency-satisfied tools — never exposing unavailable tools to models.
     */
    fun listAvailable(
        category: ToolCategory? = null,
        maxPermission: PermissionLevel? = null,
        providerKind: ToolProviderKind? = null
    ): List<ToolDescriptor> = descriptors.values
        .asSequence()
        .filter { category == null || it.category == category }
        .filter { maxPermission == null || it.permissionLevel.rank <= maxPermission.rank }
        .filter { providerKind == null || it.providerKind == providerKind }
        .filter { isAvailable(it.id) }
        .sortedBy { it.id }
        .toList()

    fun validateArguments(nameOrAlias: String, args: JsonObject): ValidationResult {
        val tool = resolve(nameOrAlias)
            ?: return ValidationResult(false, listOf("Unknown tool: '$nameOrAlias'"))

        val errors = mutableListOf<String>()
        for (param in tool.parameters) {
            val value = args[param.name]
            if (value == null) {
                if (param.required) {
                    errors += "Missing required parameter '${param.name}' for tool '${tool.id}'"
                }
                continue
            }
            if (!matchesType(param.type, value)) {
                errors += "Parameter '${param.name}' expects ${param.type}, got ${describeType(value)}"
            }
        }
        return ValidationResult(valid = errors.isEmpty(), errors = errors)
    }

    private fun matchesType(expected: String, element: JsonElement): Boolean = when (expected.lowercase()) {
        "string" -> element is JsonPrimitive && element.isString
        "integer" -> element is JsonPrimitive && !element.isString && element.content.toLongOrNull() != null
        "number" -> element is JsonPrimitive && !element.isString && element.content.toDoubleOrNull() != null
        "boolean" -> element is JsonPrimitive && !element.isString && (element.content == "true" || element.content == "false")
        "object" -> element is JsonObject
        "array" -> element is JsonArray
        else -> true
    }

    private fun describeType(element: JsonElement): String = when {
        element is JsonObject -> "object"
        element is JsonArray -> "array"
        element is JsonPrimitive && element.isString -> "string"
        element is JsonPrimitive && (element.content == "true" || element.content == "false") -> "boolean"
        element is JsonPrimitive && element.content.toLongOrNull() != null -> "integer"
        element is JsonPrimitive && element.content.toDoubleOrNull() != null -> "number"
        else -> "unknown"
    }

    fun normalizeName(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9_.-]+"), "_")

    companion object {
        /**
         * Registers Kobrix Code's core native toolset with strict schemas and OpenCode-compatible aliases.
         */
        fun createDefault(
            shellAvailable: () -> Boolean = { true },
            browserAvailable: () -> Boolean = { true },
            mcpAvailable: () -> Boolean = { false }
        ): ToolRegistry = ToolRegistry().apply {
            register(
                ToolDescriptor(
                    id = "read_file",
                    description = "Read text content from a workspace file with optional line offset and limit.",
                    category = ToolCategory.FILESYSTEM,
                    permissionLevel = PermissionLevel.READ_ONLY,
                    aliases = listOf("read"),
                    parameters = listOf(
                        ParamSpec("path", "string", "Relative file path inside workspace", required = true),
                        ParamSpec("offset", "integer", "1-based start line"),
                        ParamSpec("limit", "integer", "Maximum lines to return")
                    )
                )
            )
            register(
                ToolDescriptor(
                    id = "write_file",
                    description = "Create or overwrite a workspace file atomically.",
                    category = ToolCategory.FILESYSTEM,
                    permissionLevel = PermissionLevel.WORKSPACE_WRITE,
                    aliases = listOf("write"),
                    parameters = listOf(
                        ParamSpec("path", "string", "Relative file path inside workspace", required = true),
                        ParamSpec("content", "string", "Complete file contents", required = true)
                    )
                )
            )
            register(
                ToolDescriptor(
                    id = "edit_file",
                    description = "Apply a surgical text replacement inside an existing workspace file.",
                    category = ToolCategory.FILESYSTEM,
                    permissionLevel = PermissionLevel.WORKSPACE_WRITE,
                    aliases = listOf("edit", "replace_file_content"),
                    parameters = listOf(
                        ParamSpec("path", "string", "Relative file path inside workspace", required = true),
                        ParamSpec("oldString", "string", "Exact existing text to replace", required = true),
                        ParamSpec("newString", "string", "Replacement text", required = true)
                    )
                )
            )
            register(
                ToolDescriptor(
                    id = "list_files",
                    description = "List immediate entries in a workspace directory.",
                    category = ToolCategory.FILESYSTEM,
                    permissionLevel = PermissionLevel.READ_ONLY,
                    aliases = listOf("list"),
                    parameters = listOf(ParamSpec("path", "string", "Relative directory path"))
                )
            )
            register(
                ToolDescriptor(
                    id = "find_files",
                    description = "Search workspace files by glob pattern.",
                    category = ToolCategory.FILESYSTEM,
                    permissionLevel = PermissionLevel.READ_ONLY,
                    aliases = listOf("glob"),
                    parameters = listOf(ParamSpec("pattern", "string", "Glob pattern (e.g. **/*.kt)", required = true))
                )
            )
            register(
                ToolDescriptor(
                    id = "grep_search",
                    description = "Search file contents in workspace using regex or literal pattern.",
                    category = ToolCategory.FILESYSTEM,
                    permissionLevel = PermissionLevel.READ_ONLY,
                    aliases = listOf("grep"),
                    parameters = listOf(ParamSpec("pattern", "string", "Regex or text pattern", required = true))
                )
            )
            register(
                ToolDescriptor(
                    id = "run_shell",
                    description = "Execute a shell command inside the active runtime (Bootstrap, PRoot, or SSH).",
                    category = ToolCategory.TERMINAL,
                    providerKind = ToolProviderKind.NATIVE,
                    permissionLevel = PermissionLevel.COMMAND_EXECUTION,
                    aliases = listOf("bash", "shell", "execute"),
                    parameters = listOf(
                        ParamSpec("command", "string", "Shell command to execute", required = true),
                        ParamSpec("timeoutSec", "integer", "Command timeout in seconds")
                    ),
                    availableCheck = shellAvailable
                )
            )
            register(
                ToolDescriptor(
                    id = "load_skill",
                    description = "Load contextual SKILL.md instructions for a specialized workflow.",
                    category = ToolCategory.SKILLS,
                    providerKind = ToolProviderKind.SKILL,
                    permissionLevel = PermissionLevel.READ_ONLY,
                    aliases = listOf("skill"),
                    parameters = listOf(ParamSpec("name", "string", "Skill name or id", required = true))
                )
            )
            register(
                ToolDescriptor(
                    id = "invoke_subagent",
                    description = "Delegate an independent task to a specialized subagent.",
                    category = ToolCategory.ORCHESTRATION,
                    providerKind = ToolProviderKind.SUBAGENT,
                    permissionLevel = PermissionLevel.WORKSPACE_WRITE,
                    aliases = listOf("subagent_spawn", "task"),
                    parameters = listOf(
                        ParamSpec("role", "string", "Subagent role", required = true),
                        ParamSpec("prompt", "string", "Task description", required = true)
                    )
                )
            )
            register(
                ToolDescriptor(
                    id = "browser_navigate",
                    description = "Navigate the built-in AI WebView browser to a URL.",
                    category = ToolCategory.BROWSER,
                    permissionLevel = PermissionLevel.NETWORK_ACCESS,
                    parameters = listOf(ParamSpec("url", "string", "Target HTTP/HTTPS URL", required = true)),
                    availableCheck = browserAvailable
                )
            )
            register(
                ToolDescriptor(
                    id = "mcp_call",
                    description = "Invoke a discovered tool on an enabled MCP server.",
                    category = ToolCategory.MCP,
                    providerKind = ToolProviderKind.MCP,
                    permissionLevel = PermissionLevel.NETWORK_ACCESS,
                    parameters = listOf(
                        ParamSpec("server_id", "string", "Connected MCP server id", required = true),
                        ParamSpec("tool", "string", "MCP tool name", required = true),
                        ParamSpec("arguments", "object", "Tool arguments JSON object")
                    ),
                    availableCheck = mcpAvailable
                )
            )
        }
    }
}
