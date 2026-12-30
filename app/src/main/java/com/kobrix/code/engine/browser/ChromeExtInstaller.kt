package com.kobrix.code.engine.browser

import com.kobrix.code.core.model.BrowserExtensionItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class ChromeInstallResult(
    val extensionItem: BrowserExtensionItem,
    val unpackedDir: File?,
    val note: String
)

/**
 * Ported from AgentMT (`ChromeExtInstaller.kt`):
 * Installs real Chrome Web Store extensions (.crx URL or 32-char ID), unpacked/packed .zip packages,
 * and .user.js scripts into Kobrix Chrome Browser, extracting MV3 DNR rules + content_scripts + CSS
 * and injecting a lightweight `window.chrome` (runtime, storage.local/sync, i18n) + `GM_addStyle` shim.
 */
object ChromeExtInstaller {

    private const val MAX_EXT_PACKAGE_BYTES = 100_000_000L
    private val EXT_ID_REGEX = Regex("""(?<![a-p])[a-p]{32}(?![a-p])""")

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun extractExtensionId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.matches(Regex("^[a-p]{32}$"))) return trimmed
        if (!trimmed.contains("chromewebstore.google.com", true) &&
            !trimmed.contains("chrome.google.com/webstore", true)
        ) return null
        return EXT_ID_REGEX.find(trimmed)?.value
    }

    fun crxDownloadUrl(extId: String): String =
        "https://clients2.google.com/service/update2/crx?response=redirect&prodversion=134.0.0.0&acceptformat=crx2,crx3&x=id%3D${extId}%26uc"

    suspend fun installFromWebStore(
        urlOrId: String,
        extensionsRoot: File
    ): ChromeInstallResult = withContext(Dispatchers.IO) {
        val extId = extractExtensionId(urlOrId)
            ?: error("Could not find a 32-character Chrome extension ID in: $urlOrId")
        val req = Request.Builder()
            .url(crxDownloadUrl(extId))
            .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Chrome Web Store download failed (HTTP ${resp.code})")
            val body = resp.body ?: error("Empty response from Chrome Web Store")
            installFromStream(body.byteStream(), origin = "cws:$extId", extensionsRoot = extensionsRoot)
        }
    }

    suspend fun installFromStream(
        stream: InputStream,
        origin: String,
        extensionsRoot: File
    ): ChromeInstallResult = withContext(Dispatchers.IO) {
        val tmp = File.createTempFile("kobrix_ext_", ".pkg")
        try {
            var total = 0L
            stream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_EXT_PACKAGE_BYTES) error("Extension package too large (>100 MB)")
                        out.write(buf, 0, n)
                    }
                }
            }
            require(total >= 16L) { "Extension package is empty" }
            val head = ByteArray(minOf(total, 65_536L).toInt())
            tmp.inputStream().use { it.read(head) }
            val headText = head.take(512).toByteArray().toString(Charsets.UTF_8)
            if (headText.contains("==UserScript==")) {
                val raw = tmp.readText()
                val name = extractUserScriptTag(raw, "name") ?: "Userscript"
                val desc = extractUserScriptTag(raw, "description") ?: "Installed .user.js extension"
                val ver = extractUserScriptTag(raw, "version") ?: "1.0"
                val item = BrowserExtensionItem(
                    id = "ext-${System.currentTimeMillis()}",
                    name = name,
                    description = desc,
                    version = ver,
                    enabled = true,
                    isBuiltIn = false,
                    scriptJs = wrapGmHelper() + "\n" + raw
                )
                return@withContext ChromeInstallResult(item, null, "Installed userscript: $name")
            }

            val zipOffset = findZipOffset(head)
                ?: error("Not a valid .crx, .zip, or .user.js extension package.")

            val entries = LinkedHashMap<String, ByteArray>()
            tmp.inputStream().buffered().use { fis ->
                var rem = zipOffset.toLong()
                while (rem > 0) {
                    val skipped = fis.skip(rem)
                    if (skipped <= 0) {
                        if (fis.read() < 0) break
                        rem--
                    } else rem -= skipped
                }
                ZipInputStream(fis).use { z ->
                    var count = 0
                    while (count < 4000) {
                        val e = z.nextEntry ?: break
                        count++
                        if (e.isDirectory) continue
                        val path = e.name.replace('\\', '/').trimStart('/')
                        val lower = path.lowercase()
                        if (lower.contains("/_locales/") && !lower.contains("/_locales/en") && !lower.startsWith("_locales/en")) continue
                        if (lower.startsWith("_locales/") && !lower.startsWith("_locales/en")) continue
                        if (lower.endsWith(".json") || lower.endsWith(".js") || lower.endsWith(".mjs") ||
                            lower.endsWith(".css") || lower.endsWith(".html") || lower.endsWith(".txt")
                        ) {
                            val data = z.readBytes()
                            if (data.size <= 15_000_000) entries[path] = data
                        }
                    }
                }
            }
            installFromFilesMap(entries, origin, extensionsRoot)
        } finally {
            tmp.delete()
        }
    }

    private fun installFromFilesMap(
        entries: Map<String, ByteArray>,
        origin: String,
        extensionsRoot: File
    ): ChromeInstallResult {
        val manifestEntry = entries.entries.firstOrNull {
            it.key.equals("manifest.json", true) || (it.key.endsWith("/manifest.json", true) && it.key.count { c -> c == '/' } == 1)
        } ?: error("manifest.json not found in extension package")

        val basePrefix = manifestEntry.key.substringBeforeLast("manifest.json", "")
        val manifest = JSONObject(manifestEntry.value.toString(Charsets.UTF_8))
        val extName = resolveMsg(manifest.optString("name").ifBlank { "Chrome Extension" }, basePrefix, entries)
        val extDesc = resolveMsg(manifest.optString("description"), basePrefix, entries).ifBlank { "Chrome WebExtension" }
        val extVer = manifest.optString("version").ifBlank { "1.0" }
        val extId = if (origin.startsWith("cws:")) origin.removePrefix("cws:") else "ext-${System.currentTimeMillis()}"

        val unpackDir = File(extensionsRoot, extId.replace(Regex("[^a-zA-Z0-9._-]"), "_")).apply { mkdirs() }
        entries.forEach { (path, data) ->
            val rel = path.removePrefix(basePrefix)
            if (rel.isBlank()) return@forEach
            val out = File(unpackDir, rel).canonicalFile
            if (out.path.startsWith(unpackDir.canonicalPath + File.separator)) {
                out.parentFile?.mkdirs()
                out.writeBytes(data)
            }
        }

        val csArr = manifest.optJSONArray("content_scripts") ?: JSONArray()
        val combinedScript = StringBuilder()
        if (csArr.length() > 0) {
            combinedScript.appendLine(chromeShim(extId, extName, extVer))
            combinedScript.appendLine(wrapGmHelper())
        }

        var scriptChunks = 0
        for (i in 0 until csArr.length()) {
            val cs = csArr.optJSONObject(i) ?: continue
            val jsFiles = jsonStrings(cs.optJSONArray("js"))
            val cssFiles = jsonStrings(cs.optJSONArray("css"))
            if (jsFiles.isEmpty() && cssFiles.isEmpty()) continue
            scriptChunks++

            val cssBlob = cssFiles.mapNotNull { findAsset(basePrefix, it, entries)?.toString(Charsets.UTF_8) }.joinToString("\n")
            val jsBlob = jsFiles.mapNotNull { findAsset(basePrefix, it, entries)?.toString(Charsets.UTF_8) }.joinToString("\n;\n")
            if (cssBlob.isNotBlank()) {
                combinedScript.append("GM_addStyle(").append(JSONObject.quote(cssBlob)).append(");\n")
            }
            if (jsBlob.isNotBlank()) {
                combinedScript.append("try{\n").append(jsBlob).append("\n}catch(_kbe){}\n")
            }
        }

        val dnrCount = runCatching {
            manifest.optJSONObject("declarative_net_request")?.optJSONArray("rule_resources")?.length() ?: 0
        }.getOrDefault(0)

        if (scriptChunks == 0 && dnrCount == 0) {
            error("Extension has no web content scripts or declarative_net_request rules.")
        }

        val item = BrowserExtensionItem(
            id = extId,
            name = extName,
            description = extDesc,
            version = extVer,
            enabled = true,
            isBuiltIn = false,
            scriptJs = combinedScript.toString(),
            unpackedDirPath = unpackDir.absolutePath
        )
        return ChromeInstallResult(
            extensionItem = item,
            unpackedDir = unpackDir,
            note = "Installed $extName ($scriptChunks script(s), $dnrCount DNR ruleset(s))"
        )
    }

    private fun extractUserScriptTag(src: String, tag: String): String? =
        Regex("""//\s*@$tag\s+(.+)""").find(src)?.groupValues?.getOrNull(1)?.trim()

    private fun wrapGmHelper(): String =
        "function GM_addStyle(c){var s=document.createElement('style');s.textContent=c;(document.head||document.documentElement).appendChild(s);}"

    private fun findZipOffset(b: ByteArray): Int? {
        if (b.size < 4) return null
        if (b[0] == 0x50.toByte() && b[1] == 0x4B.toByte() && b[2] == 0x03.toByte() && b[3] == 0x04.toByte()) return 0
        if (b[0] == 0x43.toByte() && b[1] == 0x72.toByte() && b[2] == 0x32.toByte() && b[3] == 0x34.toByte() && b.size >= 16) {
            val ver = readUInt32LE(b, 4)
            if (ver == 3L && b.size >= 12) {
                val off = 12 + readUInt32LE(b, 8).toInt()
                if (off in 12 until b.size - 4 && b[off] == 0x50.toByte() && b[off + 1] == 0x4B.toByte()) return off
            } else if (ver == 2L) {
                val off = 16 + readUInt32LE(b, 8).toInt() + readUInt32LE(b, 12).toInt()
                if (off in 16 until b.size - 4 && b[off] == 0x50.toByte() && b[off + 1] == 0x4B.toByte()) return off
            }
            for (i in 4 until minOf(b.size - 4, 65_536)) {
                if (b[i] == 0x50.toByte() && b[i + 1] == 0x4B.toByte() && b[i + 2] == 0x03.toByte() && b[i + 3] == 0x04.toByte()) return i
            }
        }
        return null
    }

    private fun readUInt32LE(b: ByteArray, off: Int): Long =
        (b[off].toLong() and 0xFF) or
            ((b[off + 1].toLong() and 0xFF) shl 8) or
            ((b[off + 2].toLong() and 0xFF) shl 16) or
            ((b[off + 3].toLong() and 0xFF) shl 24)

    private fun jsonStrings(arr: JSONArray?): List<String> =
        if (arr == null) emptyList()
        else (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }

    private fun findAsset(basePrefix: String, rel: String, entries: Map<String, ByteArray>): ByteArray? {
        val clean = rel.replace('\\', '/').trimStart('/', '.')
        return entries[basePrefix + clean] ?: entries[clean]
            ?: entries.entries.firstOrNull { it.key.endsWith("/$clean", true) }?.value
    }

    private fun resolveMsg(raw: String, basePrefix: String, entries: Map<String, ByteArray>): String {
        if (!raw.startsWith("__MSG_") || !raw.endsWith("__")) return raw
        val key = raw.removePrefix("__MSG_").removeSuffix("__")
        val msgBytes = findAsset(basePrefix, "_locales/en/messages.json", entries)
            ?: findAsset(basePrefix, "_locales/en_US/messages.json", entries)
            ?: return raw
        return runCatching {
            val o = JSONObject(msgBytes.toString(Charsets.UTF_8))
            o.optJSONObject(key)?.optString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: raw
    }

    private fun chromeShim(extId: String, name: String, version: String): String {
        val idQ = JSONObject.quote(extId)
        val manifestQ = JSONObject().put("name", name).put("version", version).toString()
        return """
            (function(){
              if(typeof window.chrome==='undefined')window.chrome={};
              var c=window.chrome;
              if(!c.runtime){c.runtime={id:$idQ,getManifest:function(){return $manifestQ;},getURL:function(p){return String(p||'');},sendMessage:function(m,cb){if(typeof cb==='function')try{cb(null);}catch(e){}return Promise.resolve(null);},onMessage:{addListener:function(){},removeListener:function(){}},lastError:null};}
              if(!c.i18n){c.i18n={getMessage:function(k){return k||'';},getUILanguage:function(){return navigator.language||'en';}};}
              if(!c.storage){
                var mk=function(ns){var px='__kbx_ext_'+$idQ+'_'+ns+'_';return{
                  get:function(keys,cb){var o={};try{var ls=Array.isArray(keys)?keys:(typeof keys==='string'?[keys]:(keys&&typeof keys==='object'?Object.keys(keys):[]));ls.forEach(function(k){var r=localStorage.getItem(px+k);if(r!==null){try{o[k]=JSON.parse(r);}catch(e){o[k]=r;}}});}catch(e){}if(typeof cb==='function')try{cb(o);}catch(e){}return Promise.resolve(o);},
                  set:function(items,cb){try{if(items)Object.keys(items).forEach(function(k){localStorage.setItem(px+k,JSON.stringify(items[k]));});}catch(e){}if(typeof cb==='function')try{cb();}catch(e){}return Promise.resolve();},
                  remove:function(keys,cb){try{(Array.isArray(keys)?keys:[keys]).forEach(function(k){localStorage.removeItem(px+k);});}catch(e){}if(typeof cb==='function')try{cb();}catch(e){}return Promise.resolve();}
                };};
                c.storage={local:mk('local'),sync:mk('sync'),session:mk('session'),onChanged:{addListener:function(){},removeListener:function(){}}};
              }
            })();
        """.trimIndent()
    }
}
