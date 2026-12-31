package com.kobrix.code.engine.core

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@Serializable
data class LanguagePackMeta(
    val code: String,
    val name: String,
    val native_name: String,
    val rtl: Boolean = false,
    val path: String
)

@Serializable
data class LanguageIndex(
    val format_version: Int = 1,
    val app_version: String = "",
    val languages: List<LanguagePackMeta> = emptyList()
)

/**
 * Runtime language pack manager backed by `inyogeshwar/kobrix-languages`.
 * Keeps the core APK tiny while allowing users to download and switch languages (including RTL).
 */
object KobrixI18n {

    const val INDEX_URL = "https://raw.githubusercontent.com/inyogeshwar/kobrix-languages/main/index.json"
    private const val RAW_BASE = "https://raw.githubusercontent.com/inyogeshwar/kobrix-languages/main/"

    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val _strings = MutableStateFlow<Map<String, String>>(emptyMap())
    val strings: StateFlow<Map<String, String>> = _strings.asStateFlow()

    private val _isRtl = MutableStateFlow(false)
    val isRtl: StateFlow<Boolean> = _isRtl.asStateFlow()

    private val _activeCode = MutableStateFlow("en")
    val activeCode: StateFlow<String> = _activeCode.asStateFlow()

    fun tr(key: String, fallback: String): String =
        _strings.value[key]?.takeIf { it.isNotBlank() } ?: fallback

    @Composable
    fun trState(key: String, fallback: String): String {
        val map by strings.collectAsState()
        return map[key]?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun loadCached(context: Context, code: String) {
        val clean = code.trim().ifBlank { "en" }
        _activeCode.value = clean
        _isRtl.value = clean.equals("ar", true) || clean.equals("fa", true) || clean.equals("ur", true)
        if (clean == "en") {
            _strings.value = emptyMap()
            return
        }
        val file = File(context.filesDir, "languages/$clean.json")
        if (file.exists()) {
            runCatching { parsePack(file.readText()) }.getOrNull()?.let { map ->
                _strings.value = map
            }
        }
    }

    suspend fun fetchIndex(): Result<List<LanguagePackMeta>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(INDEX_URL).header("User-Agent", "KobrixCode/1.7").get().build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} fetching language index")
                resp.body?.string().orEmpty()
            }
            json.decodeFromString<LanguageIndex>(body).languages
        }
    }

    suspend fun downloadAndApply(context: Context, meta: LanguagePackMeta): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (meta.code == "en") {
                _activeCode.value = "en"
                _isRtl.value = false
                _strings.value = emptyMap()
                return@runCatching
            }
            val url = if (meta.path.startsWith("http")) meta.path else "$RAW_BASE${meta.path.trimStart('/')}"
            val req = Request.Builder().url(url).header("User-Agent", "KobrixCode/1.7").get().build()
            val raw = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} downloading ${meta.code} pack")
                resp.body?.string().orEmpty()
            }
            val parsed = parsePack(raw)
            val dir = File(context.filesDir, "languages").apply { mkdirs() }
            File(dir, "${meta.code}.json").writeText(raw)
            _activeCode.value = meta.code
            _isRtl.value = meta.rtl
            _strings.value = parsed
        }
    }

    private fun parsePack(raw: String): Map<String, String> {
        val obj = json.parseToJsonElement(raw).jsonObject
        val map = LinkedHashMap<String, String>(obj.size)
        for ((k, v) in obj) {
            val text = v.jsonPrimitive.contentOrNull ?: continue
            map[k] = text
        }
        return map
    }
}
