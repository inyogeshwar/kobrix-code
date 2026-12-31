package com.kobrix.code.engine.browser

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.util.Locale

/**
 * Kobrix Browser Engine (`NetRequestBlocker.kt`):
 * On-device network request blocker supporting:
 * 1. Curated built-in 45+ Ad & Tracker domains + same-registrable-host protection, and
 * 2. Chrome MV3 `declarative_net_request` (`rule_resources`) JSON rulesets from unpacked `.crx`/`.zip` extensions.
 */
class NetRequestBlocker {

    enum class RuleAction { BLOCK, ALLOW }

    data class DnrRule(
        val id: Int,
        val priority: Int,
        val action: RuleAction,
        val hostDomain: String? = null,
        val urlPrefix: String? = null,
        val urlSubstring: String? = null,
        val urlRegex: Regex? = null,
        val regexFilter: Regex? = null,
        val initiatorDomains: Set<String> = emptySet(),
        val excludedInitiatorDomains: Set<String> = emptySet(),
        val resourceTypes: Set<String> = emptySet()
    ) {
        fun matches(
            lowerUrl: String,
            requestHost: String,
            pageHost: String,
            resourceType: String
        ): Boolean {
            if (resourceTypes.isNotEmpty() && resourceType !in resourceTypes) return false
            if (excludedInitiatorDomains.isNotEmpty() && pageHost.isNotEmpty() &&
                excludedInitiatorDomains.any { hostMatches(pageHost, it) }
            ) return false
            if (initiatorDomains.isNotEmpty() &&
                (pageHost.isEmpty() || initiatorDomains.none { hostMatches(pageHost, it) })
            ) return false
            if (hostDomain != null && (requestHost.isEmpty() || !hostMatches(requestHost, hostDomain))) return false
            if (urlPrefix != null && !lowerUrl.startsWith(urlPrefix)) return false
            if (urlSubstring != null && !lowerUrl.contains(urlSubstring)) return false
            if (urlRegex != null && !urlRegex.containsMatchIn(lowerUrl)) return false
            if (regexFilter != null && !regexFilter.containsMatchIn(lowerUrl)) return false
            return hostDomain != null || urlPrefix != null || urlSubstring != null || urlRegex != null || regexFilter != null
        }
    }

    private data class Snapshot(
        val hostBlockRules: Map<String, List<DnrRule>>,
        val generalBlockRules: List<DnrRule>,
        val allowRules: List<DnrRule>,
        val totalRules: Int
    )

    @Volatile
    private var snapshot = Snapshot(emptyMap(), emptyList(), emptyList(), 0)

    val loadedExtensionRuleCount: Int get() = snapshot.totalRules

    fun reloadFromDirs(enabledExtensionDirs: List<File>) {
        val hostMap = HashMap<String, MutableList<DnrRule>>()
        val general = ArrayList<DnrRule>()
        val allow = ArrayList<DnrRule>()
        var count = 0

        for (dir in enabledExtensionDirs) {
            val manifestFile = File(dir, "manifest.json")
            if (!manifestFile.isFile) continue
            val manifest = runCatching { JSONObject(manifestFile.readText()) }.getOrNull() ?: continue
            val dnr = manifest.optJSONObject("declarative_net_request") ?: continue
            val resources = dnr.optJSONArray("rule_resources") ?: continue
            val canonicalRoot = runCatching { dir.canonicalPath + File.separator }.getOrNull() ?: continue

            for (i in 0 until resources.length()) {
                val res = resources.optJSONObject(i) ?: continue
                if (!res.optBoolean("enabled", true)) continue
                val relPath = res.optString("path").trimStart('/').replace('\\', '/')
                if (relPath.isBlank()) continue
                val f = File(dir, relPath).canonicalFile
                if (!f.path.startsWith(canonicalRoot) || !f.isFile) continue
                val arr = runCatching { JSONArray(f.readText()) }.getOrNull() ?: continue
                for (j in 0 until arr.length()) {
                    if (count >= MAX_RULES_TOTAL) break
                    val obj = arr.optJSONObject(j) ?: continue
                    val rule = parseDnrRule(obj) ?: continue
                    count++
                    when {
                        rule.action == RuleAction.ALLOW -> allow += rule
                        rule.hostDomain != null && rule.urlRegex == null && rule.regexFilter == null ->
                            hostMap.getOrPut(rule.hostDomain) { ArrayList(2) }.add(rule)
                        else -> general += rule
                    }
                }
            }
        }
        snapshot = Snapshot(hostMap, general, allow, count)
    }

    fun shouldBlock(
        requestUrl: String,
        pageUrl: String,
        resourceType: String,
        isMainFrame: Boolean,
        builtInEnabled: Boolean
    ): Boolean {
        if (isMainFrame) return false
        val lower = requestUrl.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false

        val reqHost = extractHost(lower)
        val pageHost = extractHost(pageUrl.lowercase(Locale.US))
        if (reqHost.isEmpty()) return false

        val snap = snapshot
        if (snap.allowRules.any { it.matches(lower, reqHost, pageHost, resourceType) }) {
            return false
        }

        if (snap.hostBlockRules.isNotEmpty()) {
            var cur = reqHost
            while (cur.isNotEmpty()) {
                val list = snap.hostBlockRules[cur]
                if (list != null && list.any { it.matches(lower, reqHost, pageHost, resourceType) }) {
                    return true
                }
                val dot = cur.indexOf('.')
                cur = if (dot >= 0) cur.substring(dot + 1) else ""
            }
        }

        if (snap.generalBlockRules.any { it.matches(lower, reqHost, pageHost, resourceType) }) {
            return true
        }

        if (builtInEnabled && !sameRegistrableHost(reqHost, pageHost)) {
            if (isBuiltInBlockedHost(reqHost)) return true
            if (BUILTIN_PATH_HINTS.any { lower.contains(it) }) return true
        }
        return false
    }

    companion object {
        private const val MAX_RULES_TOTAL = 60_000

        internal fun parseDnrRule(o: JSONObject): DnrRule? {
            val actionObj = o.optJSONObject("action") ?: return null
            val actionType = actionObj.optString("type").lowercase(Locale.US)
            val action = when (actionType) {
                "block" -> RuleAction.BLOCK
                "allow", "allowallrequests" -> RuleAction.ALLOW
                else -> return null
            }
            val cond = o.optJSONObject("condition") ?: return null
            val urlFilter = cond.optString("urlFilter").trim()
            val regexStr = cond.optString("regexFilter").trim()
            val caseSensitive = cond.optBoolean("isUrlFilterCaseSensitive", false)

            var hostDomain: String? = null
            var urlPrefix: String? = null
            var urlSubstring: String? = null
            var urlRegex: Regex? = null

            if (urlFilter.isNotEmpty()) {
                val norm = if (caseSensitive) urlFilter else urlFilter.lowercase(Locale.US)
                when {
                    norm.startsWith("||") -> {
                        val rest = norm.removePrefix("||")
                        val end = rest.indexOfFirst { it == '^' || it == '/' || it == '*' || it == '?' }
                        val dom = (if (end >= 0) rest.substring(0, end) else rest).trimEnd('.')
                        val tail = if (end >= 0) rest.substring(end) else ""
                        if (dom.isNotEmpty() && !dom.contains('*')) {
                            hostDomain = dom
                            if (tail.isNotEmpty() && tail != "^" && tail != "^*") {
                                val cleanedTail = tail.removePrefix("^")
                                if (cleanedTail.contains('*') || cleanedTail.contains('^')) {
                                    urlRegex = compileAdblockGlob(norm)
                                } else if (cleanedTail.isNotEmpty()) {
                                    urlSubstring = cleanedTail
                                }
                            }
                        } else {
                            urlRegex = compileAdblockGlob(norm)
                        }
                    }
                    norm.startsWith("|") && !norm.startsWith("||") -> {
                        val rest = norm.removePrefix("|")
                        if (!rest.contains('*') && !rest.contains('^')) urlPrefix = rest
                        else urlRegex = compileAdblockGlob(norm)
                    }
                    norm.contains('*') || norm.contains('^') -> urlRegex = compileAdblockGlob(norm)
                    else -> urlSubstring = norm
                }
            }

            val compiledRegex = regexStr.takeIf { it.isNotEmpty() && isSafeRegex(it) }?.let {
                runCatching { Regex(it, if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)) }.getOrNull()
            }

            if (hostDomain == null && urlPrefix == null && urlSubstring == null && urlRegex == null && compiledRegex == null) {
                val reqDomains = stringSet(cond.optJSONArray("requestDomains"))
                if (reqDomains.size == 1) hostDomain = reqDomains.first() else return null
            }

            val initDomains = stringSet(cond.optJSONArray("initiatorDomains")) + stringSet(cond.optJSONArray("domains"))
            val exclDomains = stringSet(cond.optJSONArray("excludedInitiatorDomains")) + stringSet(cond.optJSONArray("excludedDomains"))
            val resTypes = stringSet(cond.optJSONArray("resourceTypes"))

            return DnrRule(
                id = o.optInt("id", 0),
                priority = o.optInt("priority", 1),
                action = action,
                hostDomain = hostDomain,
                urlPrefix = urlPrefix,
                urlSubstring = urlSubstring,
                urlRegex = urlRegex,
                regexFilter = compiledRegex,
                initiatorDomains = initDomains,
                excludedInitiatorDomains = exclDomains,
                resourceTypes = resTypes
            )
        }

        private fun compileAdblockGlob(filter: String): Regex? = runCatching {
            val sb = StringBuilder()
            var i = 0
            if (filter.startsWith("||")) {
                sb.append("^https?://([^/]+\\.)?")
                i = 2
            } else if (filter.startsWith("|")) {
                sb.append("^")
                i = 1
            }
            while (i < filter.length) {
                val c = filter[i]
                when (c) {
                    '*' -> sb.append(".*")
                    '^' -> sb.append("(?:[^a-zA-Z0-9_.%-]|$)")
                    '|' -> if (i == filter.length - 1) sb.append("$") else sb.append("\\|")
                    else -> sb.append(Regex.escape(c.toString()))
                }
                i++
            }
            Regex(sb.toString(), RegexOption.IGNORE_CASE)
        }.getOrNull()

        private fun stringSet(arr: JSONArray?): Set<String> {
            if (arr == null || arr.length() == 0) return emptySet()
            val out = HashSet<String>(arr.length())
            for (i in 0 until arr.length()) {
                val v = arr.optString(i).trim().lowercase(Locale.US)
                if (v.isNotEmpty()) out += v
            }
            return out
        }

        fun extractHost(url: String): String = runCatching {
            URI(url).host.orEmpty().lowercase(Locale.US).trimEnd('.')
        }.getOrElse {
            url.substringAfter("://", "").substringBefore('/').substringBefore(':').lowercase(Locale.US)
        }

        fun hostMatches(host: String, domain: String): Boolean =
            host == domain || host.endsWith(".$domain")

        private val NESTED_QUANTIFIER_RX = Regex("""\([^)]*[+*][^)]*\)[+*]""")
        private val TWO_LABEL_PUBLIC_SUFFIXES = hashSetOf(
            "co.in", "net.in", "org.in", "gov.in", "edu.in", "ac.in",
            "co.uk", "org.uk", "ac.uk", "gov.uk", "com.au", "net.au", "org.au",
            "co.jp", "ne.jp", "or.jp", "com.br", "co.nz", "co.za", "com.mx", "com.sg"
        )

        private fun isSafeRegex(pattern: String): Boolean =
            pattern.length <= 256 && !NESTED_QUANTIFIER_RX.containsMatchIn(pattern)

        private fun sameRegistrableHost(a: String, b: String): Boolean {
            if (a.isEmpty() || b.isEmpty()) return false
            if (a == b) return true
            val aParts = a.split('.')
            val bParts = b.split('.')
            if (aParts.size < 2 || bParts.size < 2) return false
            val aTake = if (aParts.size >= 3 && aParts.takeLast(2).joinToString(".") in TWO_LABEL_PUBLIC_SUFFIXES) 3 else 2
            val bTake = if (bParts.size >= 3 && bParts.takeLast(2).joinToString(".") in TWO_LABEL_PUBLIC_SUFFIXES) 3 else 2
            return aTake == bTake && aParts.takeLast(aTake) == bParts.takeLast(bTake)
        }

        fun inferResourceType(url: String, accept: String? = null, isMainFrame: Boolean = false): String {
            if (isMainFrame) return "main_frame"
            val path = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
            return when {
                path.endsWith(".js") || path.endsWith(".mjs") -> "script"
                path.endsWith(".css") -> "stylesheet"
                path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                    path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".svg") ||
                    path.endsWith(".ico") -> "image"
                path.endsWith(".woff") || path.endsWith(".woff2") || path.endsWith(".ttf") ||
                    path.endsWith(".otf") -> "font"
                path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".m3u8") ||
                    path.endsWith(".mp3") -> "media"
                accept != null && accept.contains("text/css", true) -> "stylesheet"
                accept != null && accept.contains("image/", true) -> "image"
                else -> "xmlhttprequest"
            }
        }

        private fun isBuiltInBlockedHost(host: String): Boolean {
            var cur = host
            while (cur.isNotEmpty()) {
                if (cur in BUILTIN_AD_HOSTS) return true
                val dot = cur.indexOf('.')
                cur = if (dot >= 0) cur.substring(dot + 1) else ""
            }
            return false
        }

        private val BUILTIN_PATH_HINTS = listOf(
            "/pagead/", "/ads/ga-audiences", "/ptracking", "/api/stats/ads",
            "googlesyndication.com/pagead", "googleadservices.com/pagead"
        )

        private val BUILTIN_AD_HOSTS = hashSetOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "adservice.google.com", "adservice.google.co.in", "adsystem.com",
            "amazon-adsystem.com", "adnxs.com", "criteo.com", "criteo.net",
            "taboola.com", "outbrain.com", "pubmatic.com", "rubiconproject.com",
            "openx.net", "casalemedia.com", "adsrvr.org", "demdex.net",
            "moatads.com", "scorecardresearch.com", "quantserve.com", "chartbeat.net",
            "ads-twitter.com", "analytics.tiktok.com", "an.facebook.com",
            "adcolony.com", "applovin.com", "unityads.unity3d.com", "vungle.com",
            "inmobi.com", "smaato.net", "tapjoy.com", "mopub.com", "flurry.com",
            "media.net", "revcontent.com", "mgid.com", "zedo.com", "propellerads.com",
            "popads.net", "popcash.net", "exoclick.com", "juicyads.com",
            "trafficjunky.net", "adsterra.com", "bidswitch.net", "smartadserver.com",
            "3lift.com", "sharethrough.com", "indexexchange.com", "yahoo.com.ads",
            "advertising.com", "adform.net", "omtrdc.net", "2mdn.net",
            "imrworldwide.com", "hotjar.com", "fullstory.com"
        )
    }
}
