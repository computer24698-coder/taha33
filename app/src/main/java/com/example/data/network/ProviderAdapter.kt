package com.example.data.network

import com.example.data.local.AiModelEntity
import com.example.data.local.ApiProviderEntity
import com.example.data.local.AuthType
import com.example.data.local.ModelCapability
import com.example.data.local.ProviderFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val role: String, // "user" or "assistant"
    val text: String,
    val imageBase64: String? = null,
    val imageMimeType: String? = null
)

data class ChatCompletionRequest(
    val model: AiModelEntity,
    val turns: List<ChatTurn>,
    val overrideSystemPrompt: String? = null
)

sealed class StreamEvent {
    data class Delta(val text: String) : StreamEvent()
    data class Completed(
        val fullText: String,
        val inputTokens: Int?,
        val outputTokens: Int?,
        val latencyMs: Long
    ) : StreamEvent()
    data class Failed(val errorMessage: String, val latencyMs: Long) : StreamEvent()
}

data class DiscoveredModelInfo(
    val modelId: String,
    val displayName: String,
    val vendor: String,
    val capabilities: Set<ModelCapability>
)

data class ConnectionTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String,
    val discoveredModels: List<DiscoveredModelInfo> = emptyList()
)

data class ImageGenerationResult(
    val bytes: ByteArray? = null,
    val imageUrl: String? = null,
    val revisedPrompt: String? = null,
    val latencyMs: Long = 0L,
    val error: String? = null
)

data class AudioResult(
    val file: File? = null,
    val text: String? = null,
    val latencyMs: Long = 0L,
    val error: String? = null
)

class MultiProviderApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun buildClient(timeoutSec: Int): OkHttpClient {
        val sec = timeoutSec.toLong().coerceIn(10L, 180L)
        return OkHttpClient.Builder()
            .connectTimeout(sec, TimeUnit.SECONDS)
            .readTimeout(sec, TimeUnit.SECONDS)
            .writeTimeout(sec, TimeUnit.SECONDS)
            .build()
    }

    private fun sanitizeBaseUrl(raw: String): String {
        return raw.trim().trimEnd('/')
    }

    private fun validateUrl(url: String): String? {
        val parsed = url.toHttpUrlOrNull() ?: return "Invalid URL format"
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            return "Only HTTP/HTTPS URLs are supported"
        }
        return null
    }

    private fun applyAuthAndHeaders(
        builder: Request.Builder,
        url: String,
        provider: ApiProviderEntity,
        apiKey: String
    ): String {
        var finalUrl = url
        val authType = runCatching { AuthType.valueOf(provider.authType) }.getOrDefault(AuthType.BEARER)
        if (apiKey.isNotBlank()) {
            when (authType) {
                AuthType.BEARER -> builder.header("Authorization", "Bearer $apiKey")
                AuthType.X_API_KEY -> builder.header("x-api-key", apiKey)
                AuthType.X_GOOG_API_KEY -> builder.header("x-goog-api-key", apiKey)
                AuthType.CUSTOM_HEADER -> {
                    val headerName = provider.customAuthHeaderName.ifBlank { "Authorization" }
                    builder.header(headerName, apiKey)
                }
                AuthType.QUERY_PARAM -> {
                    val parsed = finalUrl.toHttpUrlOrNull()
                    if (parsed != null) {
                        val paramName = provider.customAuthHeaderName.ifBlank { "key" }
                        finalUrl = parsed.newBuilder().setQueryParameter(paramName, apiKey).build().toString()
                    }
                }
                AuthType.NONE -> Unit
            }
        }

        // Apply custom headers JSON
        runCatching {
            val obj = JSONObject(provider.customHeadersJson.ifBlank { "{}" })
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k)
                if (k.isNotBlank() && v.isNotBlank()) {
                    builder.header(k.trim(), v)
                }
            }
        }
        builder.url(finalUrl)
        return finalUrl
    }

    private fun parseErrorBody(code: Int, rawBody: String?): String {
        if (rawBody.isNullOrBlank()) return "HTTP $code"
        return runCatching {
            val json = JSONObject(rawBody)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: json.optString("detail").takeIf { it.isNotBlank() }
                ?: rawBody.take(220)
            "HTTP $code: $msg"
        }.getOrElse {
            "HTTP $code: ${rawBody.take(220)}"
        }
    }

    private fun inferVendor(modelId: String, providerName: String): String {
        val lower = modelId.lowercase()
        return when {
            lower.contains("gpt") || lower.contains("o1") || lower.contains("o3") ||
                lower.contains("o4") || lower.contains("dall-e") || lower.contains("whisper") ||
                lower.contains("tts") -> "OpenAI"
            lower.contains("gemini") || lower.contains("imagen") || lower.contains("gemma") -> "Google"
            lower.contains("claude") -> "Anthropic"
            lower.contains("llama") -> "Meta"
            lower.contains("deepseek") -> "DeepSeek"
            lower.contains("mistral") || lower.contains("mixtral") || lower.contains("codestral") -> "Mistral"
            lower.contains("qwen") -> "Alibaba Qwen"
            lower.contains("grok") -> "xAI"
            else -> providerName.ifBlank { "Custom" }
        }
    }

    private fun inferCapabilities(modelId: String, format: ProviderFormat): Set<ModelCapability> {
        val lower = modelId.lowercase()
        val caps = mutableSetOf<ModelCapability>()
        when {
            lower.contains("dall-e") || lower.contains("imagen") || lower.contains("image-gen") -> {
                caps.add(ModelCapability.IMAGE_GENERATION)
            }
            lower.startsWith("tts-") || lower.contains("-tts") -> {
                caps.add(ModelCapability.TTS)
            }
            lower.contains("whisper") || lower.contains("transcribe") -> {
                caps.add(ModelCapability.STT)
            }
            lower.contains("sora") || lower.contains("veo") -> {
                caps.add(ModelCapability.VIDEO)
            }
            else -> {
                caps.add(ModelCapability.CHAT)
                if (format != ProviderFormat.CUSTOM_REST) {
                    caps.add(ModelCapability.STREAMING)
                }
                if (lower.contains("4o") || lower.contains("4.1") || lower.contains("4.5") ||
                    lower.contains("vision") || lower.contains("gemini") || lower.contains("claude-3") ||
                    lower.contains("claude-sonnet-4") || lower.contains("claude-opus-4") ||
                    lower.contains("claude-haiku-4")
                ) {
                    caps.add(ModelCapability.VISION)
                }
                if (lower.contains("gemini-2.0-flash-exp-image") || lower.contains("image")) {
                    caps.add(ModelCapability.IMAGE_GENERATION)
                }
            }
        }
        return caps
    }

    suspend fun testConnection(
        provider: ApiProviderEntity,
        apiKey: String,
        timeoutSec: Int
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        val base = sanitizeBaseUrl(provider.baseUrl)
        val urlError = validateUrl(base)
        if (urlError != null) {
            return@withContext ConnectionTestResult(false, 0L, urlError)
        }

        val format = runCatching { ProviderFormat.valueOf(provider.format) }
            .getOrDefault(ProviderFormat.OPENAI_COMPATIBLE)
        val client = buildClient(timeoutSec)
        val start = System.currentTimeMillis()

        try {
            when (format) {
                ProviderFormat.OPENAI_COMPATIBLE,
                ProviderFormat.GOOGLE_GEMINI,
                ProviderFormat.ANTHROPIC -> {
                    val modelsResult = fetchModelsInternal(client, provider, apiKey, format)
                    val latency = System.currentTimeMillis() - start
                    if (modelsResult.isSuccess) {
                        val models = modelsResult.getOrDefault(emptyList())
                        ConnectionTestResult(
                            success = true,
                            latencyMs = latency,
                            message = "OK (${models.size} models)",
                            discoveredModels = models
                        )
                    } else {
                        ConnectionTestResult(
                            success = false,
                            latencyMs = latency,
                            message = modelsResult.exceptionOrNull()?.message ?: "Connection failed"
                        )
                    }
                }
                ProviderFormat.CUSTOM_REST -> {
                    val targetUrl = if (provider.endpointPath.isNotBlank()) {
                        "$base/${provider.endpointPath.trimStart('/')}"
                    } else {
                        base
                    }
                    val reqBuilder = Request.Builder().get()
                    applyAuthAndHeaders(reqBuilder, targetUrl, provider, apiKey)
                    client.newCall(reqBuilder.build()).execute().use { response ->
                        val latency = System.currentTimeMillis() - start
                        val bodyStr = response.body?.string()
                        if (response.isSuccessful || response.code == 405) {
                            // 405 Method Not Allowed on GET means endpoint exists and expects POST
                            ConnectionTestResult(
                                success = true,
                                latencyMs = latency,
                                message = "HTTP ${response.code} Reachable"
                            )
                        } else {
                            ConnectionTestResult(
                                success = false,
                                latencyMs = latency,
                                message = parseErrorBody(response.code, bodyStr)
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            ConnectionTestResult(
                success = false,
                latencyMs = latency,
                message = e.localizedMessage ?: "Network error"
            )
        }
    }

    suspend fun fetchModels(
        provider: ApiProviderEntity,
        apiKey: String,
        timeoutSec: Int
    ): Result<List<DiscoveredModelInfo>> = withContext(Dispatchers.IO) {
        val format = runCatching { ProviderFormat.valueOf(provider.format) }
            .getOrDefault(ProviderFormat.OPENAI_COMPATIBLE)
        fetchModelsInternal(buildClient(timeoutSec), provider, apiKey, format)
    }

    private fun fetchModelsInternal(
        client: OkHttpClient,
        provider: ApiProviderEntity,
        apiKey: String,
        format: ProviderFormat
    ): Result<List<DiscoveredModelInfo>> {
        val base = sanitizeBaseUrl(provider.baseUrl)
        val urlError = validateUrl(base)
        if (urlError != null) return Result.failure(IllegalArgumentException(urlError))

        val modelsUrl = "$base/models"
        val reqBuilder = Request.Builder().get()
        if (format == ProviderFormat.ANTHROPIC) {
            reqBuilder.header("anthropic-version", "2023-06-01")
        }
        applyAuthAndHeaders(reqBuilder, modelsUrl, provider, apiKey)

        return try {
            client.newCall(reqBuilder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(IOException(parseErrorBody(response.code, raw)))
                }
                val parsed = parseModelsJson(raw, format, provider.name)
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseModelsJson(
        raw: String,
        format: ProviderFormat,
        providerName: String
    ): List<DiscoveredModelInfo> {
        val results = mutableListOf<DiscoveredModelInfo>()
        val root = JSONObject(raw)
        when (format) {
            ProviderFormat.GOOGLE_GEMINI -> {
                val arr = root.optJSONArray("models") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val fullName = item.optString("name")
                    val id = fullName.removePrefix("models/")
                    if (id.isBlank()) continue
                    val display = item.optString("displayName").ifBlank { id }
                    val methods = item.optJSONArray("supportedGenerationMethods")
                    val methodList = buildList {
                        if (methods != null) {
                            for (m in 0 until methods.length()) add(methods.optString(m))
                        }
                    }
                    if (methodList.isNotEmpty() &&
                        !methodList.contains("generateContent") &&
                        !methodList.contains("predict")
                    ) {
                        continue
                    }
                    val caps = inferCapabilities(id, format)
                    results.add(
                        DiscoveredModelInfo(
                            modelId = id,
                            displayName = display,
                            vendor = inferVendor(id, providerName),
                            capabilities = caps
                        )
                    )
                }
            }
            ProviderFormat.OPENAI_COMPATIBLE,
            ProviderFormat.ANTHROPIC,
            ProviderFormat.CUSTOM_REST -> {
                val arr = root.optJSONArray("data") ?: root.optJSONArray("models") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { item.optString("name") }
                    if (id.isBlank()) continue
                    val display = item.optString("display_name").ifBlank { id }
                    results.add(
                        DiscoveredModelInfo(
                            modelId = id,
                            displayName = display,
                            vendor = inferVendor(id, providerName),
                            capabilities = inferCapabilities(id, format)
                        )
                    )
                }
            }
        }
        return results.sortedBy { it.displayName.lowercase() }
    }

    fun streamChat(
        provider: ApiProviderEntity,
        apiKey: String,
        request: ChatCompletionRequest,
        timeoutSec: Int
    ): Flow<StreamEvent> = callbackFlow {
        val base = sanitizeBaseUrl(provider.baseUrl)
        val urlError = validateUrl(base)
        if (urlError != null) {
            trySend(StreamEvent.Failed(urlError, 0L))
            close()
            return@callbackFlow
        }

        val format = runCatching { ProviderFormat.valueOf(provider.format) }
            .getOrDefault(ProviderFormat.OPENAI_COMPATIBLE)
        val client = buildClient(timeoutSec)
        val start = System.currentTimeMillis()

        val httpRequest = try {
            buildChatHttpRequest(provider, apiKey, format, request)
        } catch (e: Exception) {
            trySend(StreamEvent.Failed(e.localizedMessage ?: "Request build failed", 0L))
            close()
            return@callbackFlow
        }

        val call = client.newCall(httpRequest)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                val latency = System.currentTimeMillis() - start
                if (!call.isCanceled()) {
                    trySend(StreamEvent.Failed(e.localizedMessage ?: "Network request failed", latency))
                }
                close()
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    if (!res.isSuccessful) {
                        val latency = System.currentTimeMillis() - start
                        val err = parseErrorBody(res.code, res.body?.string())
                        trySend(StreamEvent.Failed(err, latency))
                        close()
                        return
                    }

                    val contentType = res.header("Content-Type").orEmpty().lowercase()
                    val body = res.body
                    if (body == null) {
                        trySend(StreamEvent.Failed("Empty response body", System.currentTimeMillis() - start))
                        close()
                        return
                    }

                    val accumulated = StringBuilder()
                    var inputTokens: Int? = null
                    var outputTokens: Int? = null

                    try {
                        if (contentType.contains("text/event-stream") ||
                            format != ProviderFormat.CUSTOM_REST
                        ) {
                            val source = body.source()
                            var currentEventName = ""
                            while (!source.exhausted() && !call.isCanceled()) {
                                val line = source.readUtf8Line() ?: break
                                if (line.startsWith("event:")) {
                                    currentEventName = line.removePrefix("event:").trim()
                                    continue
                                }
                                if (line.startsWith("data:")) {
                                    val data = line.removePrefix("data:").trim()
                                    if (data == "[DONE]") break
                                    if (data.isBlank()) continue

                                    // Check if non-SSE JSON error or single response slipped in
                                    when (format) {
                                        ProviderFormat.OPENAI_COMPATIBLE,
                                        ProviderFormat.CUSTOM_REST -> {
                                            val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                                            val usage = json.optJSONObject("usage")
                                            if (usage != null) {
                                                if (usage.has("prompt_tokens")) inputTokens = usage.optInt("prompt_tokens")
                                                if (usage.has("completion_tokens")) outputTokens = usage.optInt("completion_tokens")
                                            }
                                            val deltaText = extractOpenAiDelta(json)
                                            if (!deltaText.isNullOrEmpty()) {
                                                accumulated.append(deltaText)
                                                trySend(StreamEvent.Delta(deltaText))
                                            }
                                        }
                                        ProviderFormat.GOOGLE_GEMINI -> {
                                            val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                                            val usage = json.optJSONObject("usageMetadata")
                                            if (usage != null) {
                                                if (usage.has("promptTokenCount")) inputTokens = usage.optInt("promptTokenCount")
                                                if (usage.has("candidatesTokenCount")) outputTokens = usage.optInt("candidatesTokenCount")
                                            }
                                            val deltaText = extractGeminiText(json)
                                            if (!deltaText.isNullOrEmpty()) {
                                                accumulated.append(deltaText)
                                                trySend(StreamEvent.Delta(deltaText))
                                            }
                                        }
                                        ProviderFormat.ANTHROPIC -> {
                                            val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                                            val type = json.optString("type").ifBlank { currentEventName }
                                            when (type) {
                                                "message_start" -> {
                                                    val u = json.optJSONObject("message")?.optJSONObject("usage")
                                                    if (u != null && u.has("input_tokens")) {
                                                        inputTokens = u.optInt("input_tokens")
                                                    }
                                                }
                                                "content_block_delta" -> {
                                                    val text = json.optJSONObject("delta")?.optString("text")
                                                    if (!text.isNullOrEmpty()) {
                                                        accumulated.append(text)
                                                        trySend(StreamEvent.Delta(text))
                                                    }
                                                }
                                                "message_delta" -> {
                                                    val u = json.optJSONObject("usage")
                                                    if (u != null && u.has("output_tokens")) {
                                                        outputTokens = u.optInt("output_tokens")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (accumulated.isEmpty() && line.trimStart().startsWith("{")) {
                                    // Non-streaming JSON returned directly
                                    val rest = line + "\n" + source.readUtf8()
                                    val extracted = extractFallbackJsonText(rest)
                                    if (extracted != null) {
                                        accumulated.append(extracted)
                                        trySend(StreamEvent.Delta(extracted))
                                    }
                                    break
                                }
                            }
                        } else {
                            val raw = body.string()
                            val extracted = extractFallbackJsonText(raw) ?: raw
                            accumulated.append(extracted)
                            trySend(StreamEvent.Delta(extracted))
                        }

                        val latency = System.currentTimeMillis() - start
                        if (!call.isCanceled()) {
                            trySend(
                                StreamEvent.Completed(
                                    fullText = accumulated.toString(),
                                    inputTokens = inputTokens,
                                    outputTokens = outputTokens,
                                    latencyMs = latency
                                )
                            )
                        }
                    } catch (e: Exception) {
                        val latency = System.currentTimeMillis() - start
                        if (!call.isCanceled()) {
                            trySend(
                                StreamEvent.Failed(
                                    e.localizedMessage ?: "Stream parsing error",
                                    latency
                                )
                            )
                        }
                    } finally {
                        close()
                    }
                }
            }
        })

        awaitClose {
            call.cancel()
        }
    }

    private fun buildChatHttpRequest(
        provider: ApiProviderEntity,
        apiKey: String,
        format: ProviderFormat,
        req: ChatCompletionRequest
    ): Request {
        val base = sanitizeBaseUrl(provider.baseUrl)
        val systemPrompt = (req.overrideSystemPrompt ?: req.model.systemPrompt).trim()
        val payload = JSONObject()

        // Merge custom JSON parameters first so core fields remain consistent
        runCatching {
            val custom = JSONObject(provider.customParamsJson.ifBlank { "{}" })
            val keys = custom.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                payload.put(k, custom.get(k))
            }
        }

        val targetUrl: String
        val builder = Request.Builder()

        when (format) {
            ProviderFormat.OPENAI_COMPATIBLE -> {
                targetUrl = if (provider.endpointPath.isNotBlank()) {
                    "$base/${provider.endpointPath.trimStart('/')}"
                } else {
                    "$base/chat/completions"
                }
                payload.put("model", req.model.modelId)
                payload.put("stream", true)
                req.model.temperature?.let { payload.put("temperature", it.toDouble()) }
                req.model.topP?.let { payload.put("top_p", it.toDouble()) }
                req.model.maxOutputTokens?.let { payload.put("max_tokens", it) }
                req.model.frequencyPenalty?.let { payload.put("frequency_penalty", it.toDouble()) }
                req.model.presencePenalty?.let { payload.put("presence_penalty", it.toDouble()) }

                val messagesArr = JSONArray()
                if (systemPrompt.isNotEmpty()) {
                    messagesArr.put(JSONObject().put("role", "system").put("content", systemPrompt))
                }
                req.turns.forEach { turn ->
                    val msgObj = JSONObject().put("role", turn.role)
                    if (!turn.imageBase64.isNullOrBlank()) {
                        val contentArr = JSONArray()
                        contentArr.put(JSONObject().put("type", "text").put("text", turn.text))
                        val mime = turn.imageMimeType ?: "image/jpeg"
                        contentArr.put(
                            JSONObject().put("type", "image_url").put(
                                "image_url",
                                JSONObject().put("url", "data:$mime;base64,${turn.imageBase64}")
                            )
                        )
                        msgObj.put("content", contentArr)
                    } else {
                        msgObj.put("content", turn.text)
                    }
                    messagesArr.put(msgObj)
                }
                payload.put("messages", messagesArr)
            }

            ProviderFormat.GOOGLE_GEMINI -> {
                val path = if (provider.endpointPath.isNotBlank()) {
                    "$base/${provider.endpointPath.trimStart('/')}"
                } else {
                    "$base/models/${req.model.modelId}:streamGenerateContent?alt=sse"
                }
                targetUrl = path

                if (systemPrompt.isNotEmpty()) {
                    payload.put(
                        "systemInstruction",
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                    )
                }

                val contentsArr = JSONArray()
                req.turns.forEach { turn ->
                    val role = if (turn.role == "assistant") "model" else "user"
                    val partsArr = JSONArray()
                    if (turn.text.isNotEmpty()) {
                        partsArr.put(JSONObject().put("text", turn.text))
                    }
                    if (!turn.imageBase64.isNullOrBlank()) {
                        partsArr.put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject()
                                    .put("mimeType", turn.imageMimeType ?: "image/jpeg")
                                    .put("data", turn.imageBase64)
                            )
                        )
                    }
                    contentsArr.put(JSONObject().put("role", role).put("parts", partsArr))
                }
                payload.put("contents", contentsArr)

                val genConfig = JSONObject()
                req.model.temperature?.let { genConfig.put("temperature", it.toDouble()) }
                req.model.topP?.let { genConfig.put("topP", it.toDouble()) }
                req.model.maxOutputTokens?.let { genConfig.put("maxOutputTokens", it) }
                if (genConfig.length() > 0) payload.put("generationConfig", genConfig)
            }

            ProviderFormat.ANTHROPIC -> {
                targetUrl = if (provider.endpointPath.isNotBlank()) {
                    "$base/${provider.endpointPath.trimStart('/')}"
                } else {
                    "$base/messages"
                }
                builder.header("anthropic-version", "2023-06-01")
                payload.put("model", req.model.modelId)
                payload.put("stream", true)
                payload.put("max_tokens", req.model.maxOutputTokens ?: 2048)
                req.model.temperature?.let { payload.put("temperature", it.toDouble()) }
                req.model.topP?.let { payload.put("top_p", it.toDouble()) }
                if (systemPrompt.isNotEmpty()) {
                    payload.put("system", systemPrompt)
                }

                val messagesArr = JSONArray()
                req.turns.forEach { turn ->
                    val role = if (turn.role == "assistant") "assistant" else "user"
                    val msgObj = JSONObject().put("role", role)
                    if (!turn.imageBase64.isNullOrBlank()) {
                        val contentArr = JSONArray()
                        contentArr.put(
                            JSONObject().put("type", "image").put(
                                "source",
                                JSONObject()
                                    .put("type", "base64")
                                    .put("media_type", turn.imageMimeType ?: "image/jpeg")
                                    .put("data", turn.imageBase64)
                            )
                        )
                        contentArr.put(JSONObject().put("type", "text").put("text", turn.text))
                        msgObj.put("content", contentArr)
                    } else {
                        msgObj.put("content", turn.text)
                    }
                    messagesArr.put(msgObj)
                }
                payload.put("messages", messagesArr)
            }

            ProviderFormat.CUSTOM_REST -> {
                targetUrl = if (provider.endpointPath.isNotBlank()) {
                    "$base/${provider.endpointPath.trimStart('/')}"
                } else {
                    base
                }
                payload.put("model", req.model.modelId)
                val messagesArr = JSONArray()
                if (systemPrompt.isNotEmpty()) {
                    messagesArr.put(JSONObject().put("role", "system").put("content", systemPrompt))
                }
                req.turns.forEach { turn ->
                    messagesArr.put(JSONObject().put("role", turn.role).put("content", turn.text))
                }
                payload.put("messages", messagesArr)
                payload.put("prompt", req.turns.lastOrNull()?.text.orEmpty())
            }
        }

        builder.post(payload.toString().toRequestBody(jsonMediaType))
        applyAuthAndHeaders(builder, targetUrl, provider, apiKey)
        return builder.build()
    }

    private fun extractOpenAiDelta(json: JSONObject): String? {
        val choices = json.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val first = choices.optJSONObject(0) ?: return null
        val delta = first.optJSONObject("delta")
        if (delta != null && delta.has("content") && !delta.isNull("content")) {
            return delta.optString("content")
        }
        val msg = first.optJSONObject("message")
        if (msg != null && msg.has("content") && !msg.isNull("content")) {
            return msg.optString("content")
        }
        return first.optString("text").takeIf { it.isNotEmpty() }
    }

    private fun extractGeminiText(json: JSONObject): String? {
        val candidates = json.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts") ?: return null
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.has("text")) sb.append(part.optString("text"))
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    private fun extractFallbackJsonText(raw: String): String? {
        return runCatching {
            val json = JSONObject(raw)
            extractOpenAiDelta(json)
                ?: extractGeminiText(json)
                ?: json.optJSONArray("content")?.optJSONObject(0)?.optString("text")?.takeIf { it.isNotEmpty() }
                ?: json.optString("response").takeIf { it.isNotEmpty() }
                ?: json.optString("output").takeIf { it.isNotEmpty() }
                ?: json.optString("text").takeIf { it.isNotEmpty() }
                ?: json.optString("message").takeIf { it.isNotEmpty() }
                ?: json.optString("answer").takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    suspend fun generateImage(
        provider: ApiProviderEntity,
        apiKey: String,
        modelId: String,
        prompt: String,
        timeoutSec: Int
    ): ImageGenerationResult = withContext(Dispatchers.IO) {
        val base = sanitizeBaseUrl(provider.baseUrl)
        val format = runCatching { ProviderFormat.valueOf(provider.format) }
            .getOrDefault(ProviderFormat.OPENAI_COMPATIBLE)
        val client = buildClient(timeoutSec)
        val start = System.currentTimeMillis()

        try {
            when (format) {
                ProviderFormat.OPENAI_COMPATIBLE -> {
                    val body = JSONObject()
                        .put("model", modelId)
                        .put("prompt", prompt)
                        .put("n", 1)
                        .put("size", "1024x1024")
                    val reqBuilder = Request.Builder().post(body.toString().toRequestBody(jsonMediaType))
                    applyAuthAndHeaders(reqBuilder, "$base/images/generations", provider, apiKey)
                    client.newCall(reqBuilder.build()).execute().use { res ->
                        val latency = System.currentTimeMillis() - start
                        val raw = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            return@withContext ImageGenerationResult(
                                latencyMs = latency,
                                error = parseErrorBody(res.code, raw)
                            )
                        }
                        val data = JSONObject(raw).optJSONArray("data")?.optJSONObject(0)
                        val b64 = data?.optString("b64_json").orEmpty()
                        val url = data?.optString("url").orEmpty()
                        val bytes = if (b64.isNotBlank()) android.util.Base64.decode(b64, android.util.Base64.DEFAULT) else null
                        ImageGenerationResult(
                            bytes = bytes,
                            imageUrl = url.ifBlank { null },
                            revisedPrompt = data?.optString("revised_prompt")?.ifBlank { null },
                            latencyMs = latency
                        )
                    }
                }
                ProviderFormat.GOOGLE_GEMINI -> {
                    val body = JSONObject()
                        .put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", prompt))
                                )
                            )
                        )
                        .put(
                            "generationConfig",
                            JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE"))
                        )
                    val reqBuilder = Request.Builder().post(body.toString().toRequestBody(jsonMediaType))
                    applyAuthAndHeaders(reqBuilder, "$base/models/$modelId:generateContent", provider, apiKey)
                    client.newCall(reqBuilder.build()).execute().use { res ->
                        val latency = System.currentTimeMillis() - start
                        val raw = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            return@withContext ImageGenerationResult(
                                latencyMs = latency,
                                error = parseErrorBody(res.code, raw)
                            )
                        }
                        val parts = JSONObject(raw)
                            .optJSONArray("candidates")?.optJSONObject(0)
                            ?.optJSONObject("content")?.optJSONArray("parts")
                        var imgBytes: ByteArray? = null
                        var caption: String? = null
                        if (parts != null) {
                            for (i in 0 until parts.length()) {
                                val p = parts.optJSONObject(i) ?: continue
                                val inline = p.optJSONObject("inlineData")
                                if (inline != null && inline.has("data")) {
                                    imgBytes = android.util.Base64.decode(
                                        inline.optString("data"),
                                        android.util.Base64.DEFAULT
                                    )
                                } else if (p.has("text")) {
                                    caption = p.optString("text")
                                }
                            }
                        }
                        ImageGenerationResult(
                            bytes = imgBytes,
                            revisedPrompt = caption,
                            latencyMs = latency,
                            error = if (imgBytes == null) "Model did not return an image payload." else null
                        )
                    }
                }
                else -> ImageGenerationResult(error = "Image generation is not supported for this API format.")
            }
        } catch (e: Exception) {
            ImageGenerationResult(
                latencyMs = System.currentTimeMillis() - start,
                error = e.localizedMessage ?: "Image generation failed"
            )
        }
    }

    suspend fun textToSpeech(
        provider: ApiProviderEntity,
        apiKey: String,
        modelId: String,
        text: String,
        cacheDir: File,
        timeoutSec: Int
    ): AudioResult = withContext(Dispatchers.IO) {
        val base = sanitizeBaseUrl(provider.baseUrl)
        val client = buildClient(timeoutSec)
        val start = System.currentTimeMillis()
        try {
            val body = JSONObject()
                .put("model", modelId)
                .put("input", text)
                .put("voice", "alloy")
            val reqBuilder = Request.Builder().post(body.toString().toRequestBody(jsonMediaType))
            applyAuthAndHeaders(reqBuilder, "$base/audio/speech", provider, apiKey)
            client.newCall(reqBuilder.build()).execute().use { res ->
                val latency = System.currentTimeMillis() - start
                if (!res.isSuccessful) {
                    return@withContext AudioResult(
                        latencyMs = latency,
                        error = parseErrorBody(res.code, res.body?.string())
                    )
                }
                val bytes = res.body?.bytes()
                if (bytes == null || bytes.isEmpty()) {
                    return@withContext AudioResult(latencyMs = latency, error = "Empty audio response")
                }
                val outFile = File(cacheDir, "nova_tts_${System.currentTimeMillis()}.mp3")
                outFile.writeBytes(bytes)
                AudioResult(file = outFile, latencyMs = latency)
            }
        } catch (e: Exception) {
            AudioResult(
                latencyMs = System.currentTimeMillis() - start,
                error = e.localizedMessage ?: "TTS failed"
            )
        }
    }

    suspend fun transcribeAudio(
        provider: ApiProviderEntity,
        apiKey: String,
        modelId: String,
        audioFile: File,
        timeoutSec: Int
    ): AudioResult = withContext(Dispatchers.IO) {
        val base = sanitizeBaseUrl(provider.baseUrl)
        val client = buildClient(timeoutSec)
        val start = System.currentTimeMillis()
        try {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("model", modelId)
                .addFormDataPart(
                    "file",
                    audioFile.name,
                    audioFile.asRequestBody("audio/*".toMediaType())
                )
                .build()
            val reqBuilder = Request.Builder().post(multipart)
            applyAuthAndHeaders(reqBuilder, "$base/audio/transcriptions", provider, apiKey)
            client.newCall(reqBuilder.build()).execute().use { res ->
                val latency = System.currentTimeMillis() - start
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext AudioResult(
                        latencyMs = latency,
                        error = parseErrorBody(res.code, raw)
                    )
                }
                val text = runCatching { JSONObject(raw).optString("text") }.getOrDefault(raw)
                AudioResult(text = text, latencyMs = latency)
            }
        } catch (e: Exception) {
            AudioResult(
                latencyMs = System.currentTimeMillis() - start,
                error = e.localizedMessage ?: "Transcription failed"
            )
        }
    }
}
