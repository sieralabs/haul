package com.sieralabs.haul.data.api

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ApiException(val code: String, message: String, val status: Int) : IOException(message)

class HaulApiClient(private val baseUrl: String) {
    @Volatile
    var sessionToken: String? = null

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun url(path: String): String = baseUrl.trimEnd('/') + path

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                val apiError = runCatching { json.decodeFromString<ApiErrorBody>(body).error }.getOrNull()
                throw ApiException(
                    apiError?.code ?: "HTTP_${response.code}",
                    apiError?.message ?: "Request failed with HTTP ${response.code}",
                    response.code,
                )
            }
            body
        }
    }

    private fun requestBuilder(path: String): Request.Builder {
        val builder = Request.Builder().url(url(path))
        sessionToken?.let { builder.header("Authorization", "Bearer $it") }
        return builder
    }

    private suspend inline fun <reified T> get(path: String): T {
        val body = execute(requestBuilder(path).get().build())
        return json.decodeFromString(body)
    }

    private suspend inline fun <reified T, reified R> post(path: String, payload: R): T {
        val encoded = json.encodeToString(payload).toRequestBody("application/json".toMediaType())
        val body = execute(requestBuilder(path).post(encoded).build())
        return json.decodeFromString(body)
    }

    suspend fun inventory(address: String, network: String, watch: Boolean): InventoryResponseDto =
        get("/v1/inventory/$address?network=$network&watch=$watch")

    suspend fun cachedInventory(address: String, network: String): InventoryResponseDto =
        get("/v1/inventory/$address/snapshot?network=$network")

    suspend fun setPin(walletAddress: String, mint: String, pinned: Boolean) {
        post<JsonObject, PinRequest>("/v1/pins", PinRequest(walletAddress, mint, pinned))
    }

    suspend fun subscribeWebhook(walletAddress: String, network: String) {
        post<JsonObject, WebhookSubscriptionRequest>("/v1/webhooks/subscriptions", WebhookSubscriptionRequest(walletAddress, network))
    }

    suspend fun prepareBurnClose(request: BurnPrepareRequest): BurnClosePlanDto =
        post("/v1/actions/burn-close/prepare", request)

    suspend fun prepareSell(owner: String, network: String, mint: String, amountRaw: String, tokenAccount: String): SellPreparationDto =
        post("/v1/actions/sell/prepare", SellPrepareRequest(owner, network, mint, amountRaw, tokenAccount))

    suspend fun submitTransaction(request: SubmitTransactionRequest): SubmitTransactionResponse =
        post("/v1/actions/submit", request)

    suspend fun recordReceipt(request: ReceiptRequest): ReceiptDto =
        post("/v1/receipts", request)

    suspend fun refreshReceipt(signature: String, owner: String, network: String): ReceiptDto =
        get("/v1/receipts/$signature?owner=$owner&network=$network")

    suspend fun genesis(address: String): GenesisLaneDto = get("/v1/genesis/$address")

    suspend fun skr(address: String): SkrPanelDto = get("/v1/skr/$address")

    suspend fun siwsNonce(walletAddress: String, network: String): SiwsNonceResponse =
        post("/v1/siws/nonce", SiwsNonceRequest(walletAddress, network))

    suspend fun siwsVerify(request: SiwsVerifyRequest): SiwsVerifyResponse =
        post("/v1/siws/verify", request)
}
