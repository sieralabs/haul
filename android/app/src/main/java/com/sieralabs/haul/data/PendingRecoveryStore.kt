package com.sieralabs.haul.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sieralabs.haul.data.api.ReceiptRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class PendingRecoveryStore(
    private val appContext: Context,
    private val json: Json,
) {
    private val pendingReceiptKey = stringPreferencesKey("pending_receipt_requests")
    private val legacyPendingReceiptKey = stringPreferencesKey("pending_receipt_request")
    private val pendingSignedTransactionsKey = stringPreferencesKey("pending_signed_transactions")

    val pendingReceiptRequests: Flow<List<ReceiptRequest>> = appContext.haulDataStore.data.map { prefs ->
        val current = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }
        val legacy = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }
        (current + legacy).mapNotNull { encoded ->
            runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
        }.distinctBy { it.signature }
    }

    suspend fun savePendingRecovery(request: ReceiptRequest, transactionBase64: String) {
        appContext.haulDataStore.edit { prefs ->
            val currentEntries = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }
            val legacyEntries = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }
            val existing = (currentEntries + legacyEntries).distinctBy { it.signature }.filterNot { it.signature == request.signature }
            prefs.remove(legacyPendingReceiptKey)
            prefs[pendingReceiptKey] = (existing + request).joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
            val entries = prefs[pendingSignedTransactionsKey].orEmpty().split('\n').filter { it.isNotBlank() }
                .mapNotNull { it.split(':', limit = 2).takeIf { parts -> parts.size == 2 }?.let { parts -> parts[0] to parts[1] } }
                .filterNot { it.first == request.signature }
            prefs[pendingSignedTransactionsKey] = (entries + (request.signature to transactionBase64)).joinToString("\n") { "${it.first}:${it.second}" }
        }
    }

    suspend fun clearPendingRecovery(signature: String) {
        appContext.haulDataStore.edit { prefs ->
            val remaining = prefs[pendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }.filterNot { it.signature == signature }
            if (remaining.isEmpty()) prefs.remove(pendingReceiptKey)
            else prefs[pendingReceiptKey] = remaining.joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
            val legacyRemaining = prefs[legacyPendingReceiptKey].orEmpty().split('\n').filter { it.isNotBlank() }.mapNotNull { encoded ->
                runCatching { json.decodeFromString(ReceiptRequest.serializer(), encoded) }.getOrNull()
            }.filterNot { it.signature == signature }
            if (legacyRemaining.isEmpty()) prefs.remove(legacyPendingReceiptKey)
            else prefs[legacyPendingReceiptKey] = legacyRemaining.joinToString("\n") { json.encodeToString(ReceiptRequest.serializer(), it) }
            val entries = prefs[pendingSignedTransactionsKey].orEmpty().split('\n').filter { it.isNotBlank() && !it.startsWith("$signature:") }
            if (entries.isEmpty()) prefs.remove(pendingSignedTransactionsKey) else prefs[pendingSignedTransactionsKey] = entries.joinToString("\n")
        }
    }

    suspend fun pendingSignedTransaction(signature: String): String? {
        return appContext.haulDataStore.data.first()[pendingSignedTransactionsKey].orEmpty().split('\n').firstOrNull { it.startsWith("$signature:") }?.substringAfter(':')
    }
}
