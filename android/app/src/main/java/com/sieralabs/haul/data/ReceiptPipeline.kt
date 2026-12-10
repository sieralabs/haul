package com.sieralabs.haul.data

import com.sieralabs.haul.data.api.ApiException
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.ReceiptRequest
import java.io.IOException
import kotlinx.coroutines.delay

class ReceiptPipeline(private val repository: HaulRepository) {
    suspend fun submitSignedTransaction(owner: String, network: String, signedTransactionBase64: String, expectedSignature: String): Boolean {
        val submitted = try {
            repository.submitTransaction(owner, network, signedTransactionBase64)
        } catch (error: Exception) {
            if (error is ApiException && error.code == "SUBMIT_SIMULATION_FAILED") {
                repository.clearPendingRecovery(expectedSignature)
                return false
            }
            throw error
        }
        if (submitted != expectedSignature) throw IOException("submitted signature did not match the wallet-signed transaction")
        return true
    }

    suspend fun recordReceiptWithRetry(request: ReceiptRequest): ReceiptDto {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                return repository.recordReceipt(request)
            } catch (error: Exception) {
                if (error is ApiException && error.code in setOf("SIWS_REQUIRED", "SESSION_WALLET_MISMATCH", "SESSION_NETWORK_MISMATCH")) throw error
                lastError = error
                if (attempt < 2) delay(1_000L * (attempt + 1))
            }
        }
        throw IOException("Transaction was submitted as ${request.signature}, but receipt recording failed. Haul kept the signature locally and will retry reconciliation.", lastError)
    }

    suspend fun reconcileReceipt(initial: ReceiptDto): ReceiptDto {
        var receipt = initial
        repeat(8) {
            if (receipt.status != "pending") return receipt
            delay(2_000)
            receipt = runCatching {
                repository.refreshReceipt(receipt.signature, receipt.walletAddress, receipt.network)
            }.getOrDefault(receipt)
        }
        return receipt
    }
}
