package com.sieralabs.haul

import com.sieralabs.haul.data.api.BurnClosePlanDto
import com.sieralabs.haul.data.api.GenesisLaneDto
import com.sieralabs.haul.data.api.InventoryResponseDto
import com.sieralabs.haul.data.api.ReceiptDto
import com.sieralabs.haul.data.api.SellPreparationDto
import com.sieralabs.haul.data.api.SkrPanelDto
import com.sieralabs.haul.domain.HaulSafetyRules

data class HaulUiState(
    val connectedAddress: String? = null,
    val watchAddress: String? = null,
    val network: String = "mainnet",
    val inventory: InventoryResponseDto? = null,
    val genesis: GenesisLaneDto? = null,
    val skr: SkrPanelDto? = null,
    val burnPlan: BurnClosePlanDto? = null,
    val sellPreparation: SellPreparationDto? = null,
    val receipt: ReceiptDto? = null,
    val receiptHistory: List<ReceiptDto> = emptyList(),
    val isSessionVerified: Boolean = false,
    val isWalletLoading: Boolean = false,
    val isInventoryLoading: Boolean = false,
    val isActionLoading: Boolean = false,
    val pendingReceiptSignature: String? = null,
    val receiptReviewSignature: String? = null,
    val message: String? = null,
    val error: String? = null,
) {
    val activeAddress: String? get() = connectedAddress ?: watchAddress
    val watchOnly: Boolean get() = connectedAddress == null && watchAddress != null
    val allTimeReclaimedLamports: Long get() = HaulSafetyRules.allTimeReclaimedLamports(receiptHistory)
    val allTimeAccountsClosed: Int get() = HaulSafetyRules.allTimeAccountsClosed(receiptHistory)
}
