package com.seupacote.dynamicisland.ai

import com.seupacote.dynamicisland.data.AiProvider
import com.seupacote.dynamicisland.data.ChatMessage
import com.seupacote.dynamicisland.data.IslandSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Cliente mínimo para Gemini (Google) e Claude (Anthropic) via REST.
 * As chaves ficam salvas só no aparelho (DataStore privado do app).
 */
object AiClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun chat(
        settings: IslandSettings,
        systemPrompt: String,
        history: List<ChatMessage>,
        webSearch: Boolean = false,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val turns = history.filterNot { it.isError }
            when (settings.aiProvider) {
                AiProvider.GEMINI -> runCatching { gemini(settings, systemPrompt, turns, webSearch) }
                    .getOrElse { if (webSearch) gemini(settings, systemPrompt, turns, false) else throw it }
                AiProvider.CLAUDE -> runCatching { claude(settings, systemPrompt, turns, webSearch) }
                    .getOrElse { if (webSearch) claude(settings, systemPrompt, turns, false) else throw it }
            }
        }
    }

    private fun gemini(s: IslandSettings, system: String, turns: List<ChatMessage>, webSearch: Boolean): String {
        require(s.geminiKey.isNotBlank()) { "Configure sua chave da API do Gemini na aba IA." }
        val body = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { addJsonObject { put("text", system) } }
            }
            putJsonArray("contents") {
                turns.forEach { m ->
                    addJsonObject {
                        put("role", if (m.fromUser) "user" else "model")
                        putJsonArray("parts") { addJsonObject { put("text", m.text) } }
                    }
                }
            }
            putJsonObject("generationConfig") { put("maxOutputTokens", 1024) }
            // Pesquisa no Google (respostas atualizadas)
            if (webSearch) putJsonArray("tools") { addJsonObject { putJsonObject("google_search") { } } }
        }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/${s.geminiModel.trim()}:generateContent")
            .header("x-goog-api-key", s.geminiKey.trim())
            .post(body.toString().toRequestBody(jsonType))
            .build()

        val root = execute(req)
        val parts = root["candidates"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray
        return parts?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            ?.joinToString("")?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: error("O Gemini não retornou texto (talvez bloqueado por filtro de segurança).")
    }

    private fun claude(s: IslandSettings, system: String, turns: List<ChatMessage>, webSearch: Boolean): String {
        require(s.claudeKey.isNotBlank()) { "Configure sua chave da API do Claude na aba IA." }
        // A API exige que a conversa comece com o usuário.
        val cleaned = turns.dropWhile { !it.fromUser }
        val body = buildJsonObject {
            put("model", s.claudeModel.trim())
            put("max_tokens", 1024)
            put("system", system)
            // Pesquisa na web (se a sua organização na Anthropic permitir)
            if (webSearch) {
                putJsonArray("tools") {
                    addJsonObject {
                        put("type", "web_search_20250305")
                        put("name", "web_search")
                        put("max_uses", 3)
                    }
                }
            }
            putJsonArray("messages") {
                cleaned.forEach { m ->
                    addJsonObject {
                        put("role", if (m.fromUser) "user" else "assistant")
                        put("content", m.text)
                    }
                }
            }
        }
        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", s.claudeKey.trim())
            .header("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(jsonType))
            .build()

        val root = execute(req)
        return root["content"]?.jsonArray
            ?.filter { it.jsonObject["type"]?.jsonPrimitive?.contentOrNull == "text" }
            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            ?.joinToString("")?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: error("O Claude não retornou texto.")
    }

    private fun execute(req: Request): JsonObject = http.newCall(req).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        val parsed = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
        if (!resp.isSuccessful) {
            val msg = parsed?.get("error")?.let { err ->
                runCatching { err.jsonObject["message"]?.jsonPrimitive?.contentOrNull }.getOrNull()
            } ?: raw.take(200)
            error("Erro ${resp.code}: $msg")
        }
        parsed ?: error("Resposta inválida da API.")
    }
}
