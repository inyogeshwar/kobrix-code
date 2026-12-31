package com.kobrix.code.engine.core

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

data class ImageGenResult(
    val relativePath: String,
    val absolutePath: String,
    val bytes: Int,
    val model: String
)

/**
 * OpenAI-compatible image generation engine (`POST /v1/images/generations`).
 * Saves generated PNGs inside `<workspace>/generated/` for immediate inline chat rendering.
 */
object KobrixImageEngine {

    private val json = Json { ignoreUnknownKeys = true }
    private val mediaJson = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun generateImage(
        workspaceDir: File,
        baseUrl: String,
        apiKey: String,
        model: String,
        prompt: String,
        size: String = "1024x1024",
        filename: String = ""
    ): ImageGenResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotBlank()) {
            "Image generation API key is not set. Add it in Settings → Search & image APIs."
        }
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotBlank()) { "Image prompt cannot be empty." }

        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "https://api.openai.com/v1" }
        val endpoint = if (cleanBase.endsWith("/images/generations")) {
            cleanBase
        } else {
            "$cleanBase/images/generations"
        }
        require(endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
            "Invalid image API base URL: $baseUrl"
        }

        val cleanModel = model.trim().ifBlank { "gpt-image-1" }
        val cleanSize = size.trim().ifBlank { "1024x1024" }

        val payload = buildJsonObject {
            put("model", JsonPrimitive(cleanModel))
            put("prompt", JsonPrimitive(cleanPrompt))
            put("size", JsonPrimitive(cleanSize))
            put("n", JsonPrimitive(1))
        }.toString()

        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $cleanKey")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(mediaJson))
            .build()

        val body = client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Image API error (HTTP ${resp.code}): ${raw.take(400)}")
            }
            raw
        }

        val root = json.parseToJsonElement(body).jsonObject
        val first = root["data"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: error("Image API returned no data items.")

        val b64 = first["b64_json"]?.jsonPrimitive?.contentOrNull
        val imgUrl = first["url"]?.jsonPrimitive?.contentOrNull

        val bytes: ByteArray = when {
            !b64.isNullOrBlank() -> Base64.decode(b64, Base64.DEFAULT)
            !imgUrl.isNullOrBlank() -> downloadImageBytes(imgUrl)
            else -> error("Image API response contained neither b64_json nor url.")
        }

        val outDir = File(workspaceDir, "generated").apply { mkdirs() }
        val safeBase = sanitizeFilename(
            filename.ifBlank { cleanPrompt.take(36) }
        )
        val outFileName = if (safeBase.endsWith(".png", true) || safeBase.endsWith(".jpg", true) || safeBase.endsWith(".webp", true)) {
            safeBase
        } else {
            "$safeBase-${System.currentTimeMillis() % 100_000}.png"
        }
        val outFile = File(outDir, outFileName)
        outFile.writeBytes(bytes)

        val relPath = outFile.relativeTo(workspaceDir).path.replace('\\', '/')
        ImageGenResult(
            relativePath = relPath,
            absolutePath = outFile.absolutePath,
            bytes = bytes.size,
            model = cleanModel
        )
    }

    private fun downloadImageBytes(url: String): ByteArray {
        require(url.startsWith("http://") || url.startsWith("https://")) {
            "Invalid image download URL"
        }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KobrixCode/1.7")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Failed to download generated image (HTTP ${resp.code})")
            resp.body?.bytes() ?: error("Empty image body")
        }
    }

    private fun sanitizeFilename(raw: String): String {
        val cleaned = raw.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9._-]+"), "_")
            .trim('_', '.')
            .take(48)
        return cleaned.ifBlank { "image" }
    }
}
