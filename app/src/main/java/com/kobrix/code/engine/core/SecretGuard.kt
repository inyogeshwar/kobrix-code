package com.kobrix.code.engine.core

import com.kobrix.code.core.storage.ProviderCatalogRepository
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ln

/**
 * Ported from AgentMT core (SecretGuard):
 * Keeps pasted API keys and tokens out of LLM prompts & transcripts using `{{secret:name}}`
 * placeholders stored encrypted on-device, resolving them only inside local tool execution
 * and redacting secrets from all tool outputs before returning to chat or logs.
 */
object SecretGuard {
    const val PREFIX = "user.secret."
    private val PLACEHOLDER = Regex("""\{\{secret:([a-z0-9_]{1,48})\}\}""")

    data class Kind(val id: String, val label: String, val regex: Regex)

    val kinds = listOf(
        Kind("anthropic_key", "Anthropic key", Regex("""sk-ant-[A-Za-z0-9_\-]{20,}""")),
        Kind("openrouter_key", "OpenRouter key", Regex("""sk-or-(?:v1-)?[A-Za-z0-9]{20,}""")),
        Kind("openai_key", "OpenAI key", Regex("""sk-(?:proj-|svcacct-|admin-)?[A-Za-z0-9_\-]{20,}""")),
        Kind("google_key", "Google API key", Regex("""AIza[0-9A-Za-z_\-]{35}""")),
        Kind("github_token", "GitHub token", Regex("""(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,}""")),
        Kind("aws_key", "AWS access key", Regex("""(?:AKIA|ASIA)[0-9A-Z]{16}""")),
        Kind("slack_token", "Slack token", Regex("""xox[abposr]-[A-Za-z0-9\-]{10,}""")),
        Kind("hf_token", "Hugging Face token", Regex("""hf_[A-Za-z0-9]{30,}""")),
        Kind("groq_key", "Groq key", Regex("""gsk_[A-Za-z0-9]{40,}"""))
    )

    private val generic = Kind(
        "secret",
        "Secret",
        Regex("""(?<![A-Za-z0-9_\-/.+=])[A-Za-z0-9_\-+/=]{32,256}(?![A-Za-z0-9_\-/.+=])""")
    )

    data class Found(val start: Int, val end: Int, val value: String, val kind: Kind)
    data class Saved(val name: String, val label: String, val value: String, val fresh: Boolean = true) {
        val placeholder get() = "{{secret:$name}}"
    }
    data class Protected(val text: String, val saved: List<Saved>)

    fun detect(text: String): List<Found> {
        val out = ArrayList<Found>()
        fun free(s: Int, e: Int) = out.none { s < it.end && e > it.start }
        for (k in kinds) {
            k.regex.findAll(text).forEach { m ->
                if (free(m.range.first, m.range.last + 1)) {
                    out += Found(m.range.first, m.range.last + 1, m.value, k)
                }
            }
        }
        generic.regex.findAll(text).forEach { m ->
            val v = m.value.trimEnd('=', '.')
            if (free(m.range.first, m.range.last + 1) && looksRandom(v)) {
                out += Found(m.range.first, m.range.first + v.length, v, generic)
            }
        }
        return out.sortedBy { it.start }
    }

    fun looksRandom(s: String): Boolean {
        if (s.length < 32) return false
        if (s.all { it.isDigit() || it in 'a'..'f' } || s.all { it.isDigit() || it in 'A'..'F' }) return false
        if (s.count { it == '/' } > 2) return false
        val hasDigit = s.any { it.isDigit() }
        val hasUpper = s.any { it.isUpperCase() }
        val hasLower = s.any { it.isLowerCase() }
        if (!(hasDigit && hasLower && hasUpper)) return false
        return entropy(s) >= 4.2
    }

    fun entropy(s: String): Double {
        val counts = s.groupingBy { it }.eachCount().values
        return counts.sumOf { c -> val p = c.toDouble() / s.length; -p * ln(p) / ln(2.0) }
    }

    fun protect(text: String, repo: ProviderCatalogRepository): Protected {
        val found = detect(text)
        if (found.isEmpty()) return Protected(text, emptyList())
        val existing = userSecrets(repo)
        val saved = LinkedHashMap<String, Saved>()
        val sb = StringBuilder()
        var last = 0
        for (f in found) {
            val known = saved[f.value] ?: existing.entries.firstOrNull { it.value == f.value }
                ?.let { Saved(it.key, f.kind.label, f.value, fresh = false) }
            val s = known ?: run {
                var name = f.kind.id
                var n = 2
                while (repo.getVaultSecret(PREFIX + name) != null || saved.values.any { it.name == name }) {
                    name = "${f.kind.id}_${n++}"
                }
                repo.putVaultSecret(PREFIX + name, f.value)
                Saved(name, f.kind.label, f.value)
            }
            saved[f.value] = s
            sb.append(text, last, f.start).append(s.placeholder)
            last = f.end
        }
        sb.append(text, last, text.length)
        return Protected(sb.toString(), saved.values.toList())
    }

    fun userSecrets(repo: ProviderCatalogRepository): Map<String, String> =
        repo.listVaultSecretKeys()
            .filter { it.startsWith(PREFIX) }
            .mapNotNull { n -> repo.getVaultSecret(n)?.let { n.removePrefix(PREFIX) to it } }
            .toMap()

    fun resolve(text: String, repo: ProviderCatalogRepository): String {
        if (!text.contains("{{secret:")) return text
        return PLACEHOLDER.replace(text) { m -> repo.getVaultSecret(PREFIX + m.groupValues[1]) ?: m.value }
    }

    fun resolveArgs(args: JSONObject, repo: ProviderCatalogRepository): JSONObject {
        if (!args.toString().contains("{{secret:")) return args
        fun walk(v: Any?): Any? = when (v) {
            is String -> resolve(v, repo)
            is JSONObject -> JSONObject().also { o -> v.keys().forEach { k -> o.put(k, walk(v.get(k))) } }
            is JSONArray -> JSONArray().also { a -> for (i in 0 until v.length()) a.put(walk(v.get(i))) }
            else -> v
        }
        return walk(args) as JSONObject
    }

    fun mask(text: String, repo: ProviderCatalogRepository): String {
        if (text.isEmpty()) return text
        var out = text
        userSecrets(repo).entries.sortedByDescending { it.value.length }.forEach { (n, v) ->
            if (v.length >= 6) out = out.replace(v, "{{secret:$n}}")
        }
        repo.listAllNonUserSecretValues().forEach { secretVal ->
            out = out.replace(secretVal, "••••••")
        }
        return redactPatterns(out)
    }

    fun redactPatterns(text: String): String {
        var out = text
        kinds.forEach { k -> out = k.regex.replace(out) { m -> m.value.take(6) + "…[redacted]" } }
        return out
    }
}
