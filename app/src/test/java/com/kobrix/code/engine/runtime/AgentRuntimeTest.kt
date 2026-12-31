package com.kobrix.code.engine.runtime

import com.kobrix.code.core.model.AgentMode
import com.kobrix.code.engine.core.PermissionDecision
import com.kobrix.code.engine.core.PermissionEngine
import com.kobrix.code.engine.opencode.OpenCodeConfigParser
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentRuntimeTest {

    @Test
    fun toolRegistryResolvesAliasesAndValidatesSchemas() {
        val registry = ToolRegistry.createDefault(mcpAvailable = { false })

        val resolved = registry.resolve("bash")
        assertNotNull(resolved)
        assertEquals("run_shell", resolved!!.id)

        val missingArg = registry.validateArguments("read", buildJsonObject {})
        assertFalse(missingArg.valid)
        assertTrue(missingArg.errors.first().contains("path"))

        val wrongType = registry.validateArguments(
            "read",
            buildJsonObject {
                put("path", "README.md")
                put("limit", "not-an-int")
            }
        )
        assertFalse(wrongType.valid)

        val valid = registry.validateArguments(
            "read",
            buildJsonObject {
                put("path", "README.md")
                put("limit", 100)
            }
        )
        assertTrue(valid.valid)

        // Unavailable MCP tool must never be listed as executable
        val availableIds = registry.listAvailable().map { it.id }
        assertFalse("mcp_call" in availableIds)
    }

    @Test
    fun errorRecoveryClassifiesAndCapsRetries() {
        val recovery = ErrorRecovery(maxConsecutiveFailures = 3)

        assertEquals(ErrorCategory.MISSING_FILE, recovery.classify("File not found: foo.kt"))
        assertEquals(ErrorCategory.TIMEOUT, recovery.classify("Command timed out after 90s"))
        assertEquals(ErrorCategory.CONFLICTING_EDIT, recovery.classify("oldString not found in a.kt"))
        assertEquals(ErrorCategory.PROVIDER_ERROR, recovery.classify("HTTP 429 rate limit exceeded"))

        val first = recovery.planRecovery("run_shell", "HTTP 429 rate limit")
        assertTrue(first.shouldRetry)
        assertFalse(first.askUser)

        recovery.planRecovery("run_shell", "HTTP 429 rate limit")
        val third = recovery.planRecovery("run_shell", "HTTP 429 rate limit")
        assertFalse(third.shouldRetry)
        assertTrue(third.askUser)

        recovery.recordSuccess("run_shell")
        val afterReset = recovery.planRecovery("run_shell", "HTTP 429 rate limit")
        assertTrue(afterReset.shouldRetry)
    }

    @Test
    fun observabilityRedactsSecretsAndTracksMetrics() {
        val obs = AgentObservability(maxEvents = 5)
        obs.record(
            ExecutionEvent(
                phase = "tool",
                toolName = "run_shell",
                ok = true,
                durationMs = 120L,
                tokenDelta = 42,
                summary = "Exported sk-1234567890abcdef and ghp_abcdefghijklmnopqrstuvwxyz"
            )
        )
        val snap = obs.snapshot()
        assertEquals(1, snap.toolCalls)
        assertEquals(0, snap.failedCalls)
        assertEquals(120L, snap.totalDurationMs)
        assertEquals(42, snap.totalTokens)

        val msg = obs.events.value.first().summary
        assertFalse(msg.contains("sk-1234567890abcdef"))
        assertFalse(msg.contains("ghp_abcdefghijklmnopqrstuvwxyz"))
        assertTrue(msg.contains("[REDACTED]"))
    }

    @Test
    fun openCodeConfigParserHandlesJsoncComments() {
        val raw = """
            {
              // Default model
              "model": "anthropic/claude-sonnet-4-5",
              /* instructions */
              "instructions": ["AGENTS.md"],
              "mcp": {
                "local": { "type": "remote", "url": "http://127.0.0.1:4096/mcp", "enabled": true }
              }
            }
        """.trimIndent()
        val cfg = OpenCodeConfigParser.parse(raw, "opencode.jsonc")
        val (provider, model) = cfg.splitModel()
        assertEquals("anthropic", provider)
        assertEquals("claude-sonnet-4-5", model)
        assertEquals(1, cfg.mcpServers.size)
        assertEquals("local", cfg.mcpServers.first().name)
    }

    @Test
    fun permissionEngineBlocksUnsafeAndChainedCommands() {
        assertEquals(
            PermissionDecision.DENY,
            PermissionEngine.decideShell("rm -rf /", AgentMode.AGENT, autoApproveSafe = true)
        )
        assertEquals(
            PermissionDecision.DENY,
            PermissionEngine.decideShell("ls", AgentMode.PLAN, autoApproveSafe = true)
        )
        assertEquals(
            PermissionDecision.ASK,
            PermissionEngine.decideShell("ls && rm temp.txt", AgentMode.AGENT, autoApproveSafe = true)
        )
        assertEquals(
            PermissionDecision.ALLOW,
            PermissionEngine.decideShell("git status", AgentMode.AGENT, autoApproveSafe = true)
        )
    }
}
