package com.kobrix.code.engine.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebSearchHit(
    val title: String,
    val url: String,
    val snippet: String,
    val source: String
)

/**
 * Kobrix Code zero-key web search cascade + SSRF-hardened web fetch engine.
 * Public-only DNS blocks loopback, RFC1918 private LAN, CGNAT, link-local,
 * cloud metadata (169.254.169.254), and multicast targets on every hop.
 */
object KobrixWebEngine {

    private val json = Json { ignoreUnknownKeys = true }

    private val publicDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            if (all.isEmpty()) throw IllegalArgumentException("Could not resolve host: $hostname")
            val blocked = all.firstOrNull { !isPublicIp(it) }
            if (blocked != null) throw IllegalArgumentException("Blocked non-public address for $hostname")
            return all
        }
    }

    private val safeClient: OkHttpClient = OkHttpClient.Builder()
        .dns(publicDns)
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun isPublicIp(ip: InetAddress): Boolean {
        if (ip.isLoopbackAddress || ip.isLinkLocalAddress || ip.isMulticastAddress ||
            ip.isAnyLocalAddress || ip.isSiteLocalAddress
        ) return false
        val bytes = ip.address
        return if (bytes.size == 4) {
            val a = bytes[0].toInt() and 0xff
            val b = bytes[1].toInt() and 0xff
            when {
                a == 0 || a == 10 || a == 127 || a >= 224 -> false
                a == 169 && b == 254 -> false
                a == 172 && b in 16..31 -> false
                a == 192 && (b == 168 || b == 0) -> false
                a == 100 && b in 64..127 -> false
                a == 198 && (b == 18 || b == 19) -> false
                else -> true
            }
        } else if (ip is Inet6Address) {
            if (ip.isIPv4CompatibleAddress) return false
            val first = bytes[0].toInt() and 0xfe
            first != 0xfc // block fc00::/7 ULA
        } else {
            false
        }
    }

    private fun validateHttpUrl(rawUrl: String): URI {
        val uri = URI(rawUrl.trim())
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") {
            throw IllegalArgumentException("Only http/https URLs are allowed: $rawUrl")
        }
        if (uri.host.isNullOrBlank()) {
            throw IllegalArgumentException("Missing host in URL: $rawUrl")
        }
        return uri
    }

    suspend fun safeFetch(rawUrl: String, maxChars: Int = 12_000): String = withContext(Dispatchers.IO) {
        var current = validateHttpUrl(rawUrl).toString()
        val maxRedirects = 5
        repeat(maxRedirects + 1) { hop ->
            val req = Request.Builder()
                .url(current)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 KobrixCode/1.6")
                .header("Accept", "text/html,application/xhtml+xml,text/plain,application/json,*/*")
                .get()
                .build()
            safeClient.newCall(req).execute().use { resp ->
                if (resp.code in 300..399) {
                    val loc = resp.header("Location")?.trim()
                        ?: error("Redirect (${resp.code}) missing Location header")
                    if (hop == maxRedirects) error("Too many redirects fetching $rawUrl")
                    current = URI(current).resolve(loc).toString()
                    validateHttpUrl(current)
                    return@use
                }
                if (!resp.isSuccessful) error("HTTP ${resp.code} fetching $current")
                val ctype = resp.header("Content-Type").orEmpty().lowercase()
                val rawBody = resp.body?.string().orEmpty()
                val text = if (ctype.contains("html") || rawBody.trimStart().startsWith("<")) {
                    htmlToReadableText(rawBody)
                } else {
                    rawBody
                }
                val clipped = if (text.length > maxChars) {
                    text.take(maxChars) + "\n\n[Truncated to $maxChars chars]"
                } else text
                return@withContext "URL: $current\n\n$clipped"
            }
        }
        error("Unable to fetch $rawUrl")
    }

    suspend fun webSearch(
        query: String,
        maxResults: Int = 6,
        domain: String? = null
    ): List<WebSearchHit> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val fullQuery = domain?.trim()?.takeIf { it.isNotBlank() }?.let { "site:$it $trimmed" } ?: trimmed
        val limit = maxResults.coerceIn(1, 12)
        val combined = LinkedHashMap<String, WebSearchHit>()

        fun addAll(items: List<WebSearchHit>) {
            for (item in items) {
                if (item.url.isBlank() || item.title.isBlank()) continue
                if (!combined.containsKey(item.url)) combined[item.url] = item
                if (combined.size >= limit) break
            }
        }

        runCatching { searchDuckDuckGoHtml(fullQuery, limit) }.getOrNull()?.let(::addAll)
        if (combined.size < limit) {
            runCatching { searchDuckDuckGoLite(fullQuery, limit) }.getOrNull()?.let(::addAll)
        }
        if (combined.size < limit) {
            runCatching { searchBingHtml(fullQuery, limit) }.getOrNull()?.let(::addAll)
        }
        if (combined.isEmpty() && (domain.isNullOrBlank() || domain.contains("wikipedia", true))) {
            runCatching { searchWikipedia(trimmed, limit) }.getOrNull()?.let(::addAll)
        }
        combined.values.toList()
    }

    private fun searchDuckDuckGoHtml(query: String, limit: Int): List<WebSearchHit> {
        val enc = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://html.duckduckgo.com/html/?q=$enc")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .get()
            .build()
        val html = safeClient.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
        if (html.isBlank()) return emptyList()
        val linkRegex = Regex("""<a[^>]*class="[^"]*result__a[^"]*"[^>]*href="([^"]+)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val snipRegex = Regex("""class="[^"]*result__snippet[^"]*"[^>]*>([\s\S]*?)</(?:a|div)>""", RegexOption.IGNORE_CASE)
        val links = linkRegex.findAll(html).toList()
        val snips = snipRegex.findAll(html).toList()
        return links.take(limit).mapIndexedNotNull { idx, m ->
            val rawHref = unescapeHtml(m.groupValues[1])
            val resolvedUrl = unwrapDuckDuckGoUrl(rawHref)
            val title = stripTags(m.groupValues[2])
            val snippet = snips.getOrNull(idx)?.let { stripTags(it.groupValues[1]) }.orEmpty()
            if (resolvedUrl.startsWith("http") && title.isNotBlank()) {
                WebSearchHit(title, resolvedUrl, snippet, "DuckDuckGo")
            } else null
        }
    }

    private fun searchDuckDuckGoLite(query: String, limit: Int): List<WebSearchHit> {
        val enc = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://lite.duckduckgo.com/lite/?q=$enc")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .get()
            .build()
        val html = safeClient.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
        if (html.isBlank()) return emptyList()
        val linkRegex = Regex("""<a[^>]*class=['"]result-link['"][^>]*href=['"]([^'"]+)['"][^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        return linkRegex.findAll(html).take(limit).mapNotNull { m ->
            val url = unwrapDuckDuckGoUrl(unescapeHtml(m.groupValues[1]))
            val title = stripTags(m.groupValues[2])
            if (url.startsWith("http") && title.isNotBlank()) {
                WebSearchHit(title, url, "", "DuckDuckGo Lite")
            } else null
        }.toList()
    }

    private fun searchBingHtml(query: String, limit: Int): List<WebSearchHit> {
        val enc = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://www.bing.com/search?q=$enc&count=$limit")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .get()
            .build()
        val html = safeClient.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
        if (html.isBlank()) return emptyList()
        val blockRegex = Regex("""<li[^>]*class="[^"]*b_algo[^"]*"[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        val aRegex = Regex("""<h2[^>]*>[\s\S]*?<a[^>]*href="(https?://[^"]+)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val pRegex = Regex("""<p[^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
        return blockRegex.findAll(html).take(limit).mapNotNull { block ->
            val chunk = block.groupValues[1]
            val a = aRegex.find(chunk) ?: return@mapNotNull null
            val url = unescapeHtml(a.groupValues[1])
            val title = stripTags(a.groupValues[2])
            val snippet = pRegex.find(chunk)?.let { stripTags(it.groupValues[1]) }.orEmpty()
            if (url.startsWith("http") && title.isNotBlank()) {
                WebSearchHit(title, url, snippet, "Bing")
            } else null
        }.toList()
    }

    private fun searchWikipedia(query: String, limit: Int): List<WebSearchHit> {
        val enc = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://en.wikipedia.org/w/api.php?action=opensearch&search=$enc&limit=$limit&format=json")
            .header("User-Agent", "KobrixCode/1.6")
            .get()
            .build()
        val body = safeClient.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
        if (body.isBlank()) return emptyList()
        val arr = json.parseToJsonElement(body).jsonArray
        if (arr.size < 4) return emptyList()
        val titles = arr[1].jsonArray
        val descs = arr[2].jsonArray
        val urls = arr[3].jsonArray
        return titles.indices.take(limit).mapNotNull { i ->
            val t = titles[i].jsonPrimitive.content
            val d = descs.getOrNull(i)?.jsonPrimitive?.content.orEmpty()
            val u = urls.getOrNull(i)?.jsonPrimitive?.content.orEmpty()
            if (u.startsWith("http") && t.isNotBlank()) WebSearchHit(t, u, d, "Wikipedia") else null
        }
    }

    private fun unwrapDuckDuckGoUrl(href: String): String {
        val clean = if (href.startsWith("//")) "https:$href" else href
        val idx = clean.indexOf("uddg=")
        if (idx >= 0) {
            val encoded = clean.substring(idx + 5).substringBefore('&')
            return runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(clean)
        }
        return clean
    }

    private fun htmlToReadableText(html: String): String = html
        .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("<noscript[\\s\\S]*?</noscript>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("</?(?:p|div|br|li|h[1-6]|tr|section|article)[^>]*>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), " ")
        .let(::unescapeHtml)
        .replace(Regex("[ \\t]+"), " ")
        .replace(Regex("\\n\\s*\\n+"), "\n\n")
        .trim()

    private fun stripTags(raw: String): String = unescapeHtml(raw.replace(Regex("<[^>]+>"), " "))
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun unescapeHtml(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")
        .replace(Regex("&#x([0-9a-fA-F]+);")) {
            runCatching { it.groupValues[1].toInt(16).toChar().toString() }.getOrDefault("")
        }
        .replace(Regex("&#(\\d+);")) {
            runCatching { it.groupValues[1].toInt().toChar().toString() }.getOrDefault("")
        }
}
