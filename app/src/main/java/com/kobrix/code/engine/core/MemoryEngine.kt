package com.kobrix.code.engine.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
enum class MemoryCategory {
    ARCHITECTURE,
    CONVENTION,
    BUG_FIX,
    WORKFLOW,
    USER_PREF
}

@Serializable
data class MemoryEntry(
    val id: String,
    val category: MemoryCategory = MemoryCategory.ARCHITECTURE,
    val title: String,
    val content: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Dual-layer persistent project memory:
 * - Structured JSON store (`.kobrix/memory.json`) for fast keyword/recency recall
 * - Synced readable markdown (`.kobrix/MEMORY.md`) so users & tools can inspect directly
 */
object MemoryEngine {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun loadEntries(workspaceRoot: File): List<MemoryEntry> {
        val jsonFile = File(workspaceRoot, ".kobrix/memory.json")
        if (jsonFile.isFile) {
            runCatching { return json.decodeFromString<List<MemoryEntry>>(jsonFile.readText()) }
        }
        val legacyMd = File(workspaceRoot, ".kobrix/MEMORY.md")
        if (legacyMd.isFile) {
            val txt = legacyMd.readText().trim()
            if (txt.isNotBlank()) {
                return listOf(
                    MemoryEntry(
                        id = "legacy-md",
                        category = MemoryCategory.ARCHITECTURE,
                        title = "Project Notes",
                        content = txt
                    )
                )
            }
        }
        return emptyList()
    }

    fun saveEntry(
        workspaceRoot: File,
        title: String,
        content: String,
        category: MemoryCategory = MemoryCategory.ARCHITECTURE,
        replaceAll: Boolean = false
    ): MemoryEntry {
        val dir = File(workspaceRoot, ".kobrix").apply { mkdirs() }
        val cleanTitle = title.trim().ifBlank { "Note" }
        val slug = cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "note" }
        val entry = MemoryEntry(
            id = slug,
            category = category,
            title = cleanTitle,
            content = content.trim(),
            updatedAtMs = System.currentTimeMillis()
        )
        val current = if (replaceAll) emptyList() else loadEntries(workspaceRoot).filterNot { it.id == slug }
        val updated = (current + entry).takeLast(60)
        File(dir, "memory.json").writeText(json.encodeToString(updated))
        syncMarkdown(dir, updated)
        return entry
    }

    fun recall(workspaceRoot: File, query: String = "", limit: Int = 10): List<MemoryEntry> {
        val all = loadEntries(workspaceRoot)
        if (all.isEmpty()) return emptyList()
        val tokens = query.lowercase().split(Regex("[^a-z0-9_]+")).filter { it.length > 2 }.toSet()
        if (tokens.isEmpty()) {
            return all.sortedByDescending { it.updatedAtMs }.take(limit)
        }
        return all.sortedByDescending { entry ->
            val haystack = "${entry.title} ${entry.content} ${entry.category.name}".lowercase()
            val hits = tokens.count { it in haystack }
            hits * 100L + (entry.updatedAtMs / 1_000_000L)
        }.take(limit)
    }

    fun formatForPrompt(workspaceRoot: File, query: String = "", maxChars: Int = 2600): String {
        val entries = recall(workspaceRoot, query, limit = 12)
        if (entries.isEmpty()) return ""
        val sb = StringBuilder("# Project Memory (.kobrix/MEMORY.md)\n")
        for (e in entries) {
            val block = "- **[${e.category.name}] ${e.title}**: ${e.content.replace('\n', ' ').take(260)}\n"
            if (sb.length + block.length > maxChars) break
            sb.append(block)
        }
        sb.append('\n')
        return sb.toString()
    }

    private fun syncMarkdown(kobrixDir: File, entries: List<MemoryEntry>) {
        val md = buildString {
            appendLine("# Kobrix Project Memory")
            appendLine()
            entries.groupBy { it.category }.forEach { (cat, list) ->
                appendLine("## ${cat.name}")
                list.forEach { e ->
                    appendLine("- **${e.title}**: ${e.content}")
                }
                appendLine()
            }
        }
        File(kobrixDir, "MEMORY.md").writeText(md)
    }
}
