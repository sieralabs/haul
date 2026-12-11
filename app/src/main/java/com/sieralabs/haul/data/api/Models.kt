package com.sieralabs.haul.data.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

@Serializable
data class JupiterRouteDto(
    val available: Boolean = false,
    val status: String = "unavailable",
    val outAmountRaw: String? = null,
    val minimumReceivedRaw: String? = null,
    val priceImpactPct: Double? = null,
)

@Serializable
data class TokenAccountDto(
    val tokenAccount: String,
    val mint: String,
    val owner: String,
    val closeAuthority: String? = null,
    val programId: String,
    val programKind: String,
    val balanceRaw: String,
    val balanceUi: Double,
    val decimals: Int,
    val lamports: Long,
    val dataLength: Int,
    val state: String,
    val isNative: Boolean,
    val isAssociatedTokenAccount: Boolean = true,
    val nftLike: Boolean,
    val extensions: List<String> = emptyList(),
    val pinned: Boolean,
    val excluded: Boolean,
    val exclusionReason: String? = null,
    val priceUsd: Double? = null,
    val marketMarkUsd: Double? = null,
    val reserveUsd: Double? = null,
    val quotedProceedsUsd: Double? = null,
    val gtScore: Double? = null,
    val mintAuthorityRenounced: Boolean? = null,
    val freezeAuthorityRenounced: Boolean? = null,
    val honeypot: Boolean? = null,
    val holders: Double? = null,
    val topHolderConcentrationPct: Double? = null,
    val name: String? = null,
    val symbol: String? = null,
    val logoUrl: String? = null,
    val jupiterRoute: JupiterRouteDto = JupiterRouteDto(),
)

@Serializable
data class InboundEventDto(
    val walletAddress: String,
    val signature: String,
    val instructionIndex: Int,
    val tokenAccount: String,
    val mint: String,
    val amountRaw: String,
    val decimals: Int? = null,
    val programId: String? = null,
    val source: String? = null,
    val blockTime: Long? = null,
    val ingestionSource: String,
    val createdAt: String,
)

@Serializable
data class InventoryResponseDto(
    val walletAddress: String,
    val network: String,
    val watchOnly: Boolean,
    val attribution: String,
    val solBalanceLamports: Long,
    val reclaimableLamports: Long,
    val reclaimableSol: Double,
    val pricedTokens: Int,
    val totalMarketMarkUsd: Double,
    val accounts: List<TokenAccountDto> = emptyList(),
    val inboundEvents: List<InboundEventDto> = emptyList(),
    val fetchedAt: String,
    val priceReferenceOnly: Boolean,
)

@Serializable
data class BurnClosePlanItemDto(
    val tokenAccount: String,
    val mint: String,
    val programId: String,
    val balanceRaw: String,
    val decimals: Int,
    val rentLamports: Long,
    val action: String,
)

@Serializable
data class SimulationDto(
    val success: Boolean,
    val error: String? = null,
    val unitsConsumed: Long? = null,
)

@Serializable
data class BurnClosePlanDto(
    val owner: String,
    val network: String,
    val items: List<BurnClosePlanItemDto>,
    val grossReclaimLamports: Long,
    val estimatedNetworkFeeLamports: Long,
    val expectedNetLamports: Long,
    val transactionBase64: String,
    val blockhash: String,
    val lastValidBlockHeight: Long,
    val simulation: SimulationDto,
    val expiresAt: String,
)

@Serializable
data class QuoteDto(
    val inputMint: String,
    val outputMint: String,
    val inAmountRaw: String,
    val outAmountRaw: String,
    val minimumReceivedRaw: String,
    val priceImpactPct: Double? = null,
)

@Serializable
data class SellPreparationDto(
    val owner: String,
    val sourceTokenAccount: String? = null,
    val quote: QuoteDto,
    val transactionBase64: String,
)

@Serializable
data class ReceiptDto(
    val signature: String,
    val walletAddress: String,
    val network: String,
    val action: String,
    val feeLamports: Long? = null,
    val grossReclaimLamports: Long? = null,
    val confirmedNetLamports: Long? = null,
    val confirmedNetSol: Double? = null,
    val accountsClosed: List<String> = emptyList(),
    val retainedHoldings: List<String> = emptyList(),
    val status: String,
    val explorerUrl: String,
    val createdAt: String,
    val confirmedAt: String? = null,
    val detailsRedacted: Boolean = true,
)

internal fun decodeStoredReceiptPayload(json: Json, payloadJson: String): ReceiptDto {
    val element = json.parseToJsonElement(payloadJson)
    val receipt = json.decodeFromJsonElement(ReceiptDto.serializer(), element)
    val hasExplicitProvenance = (element as? JsonObject)?.containsKey("detailsRedacted") == true
    return if (hasExplicitProvenance) receipt else receipt.copy(detailsRedacted = false)
}

@Serializable
data class GenesisTokenDto(
    val mint: String,
    val tokenAccount: String,
    val memberNumber: String,
)

@Serializable
data class GenesisDropDto(
    val id: String,
    val issuer: String,
    val title: String,
    val verified: Boolean,
    val mint: String,
)

@Serializable
data class GenesisLaneDto(
    val walletAddress: String,
    val verified: Boolean,
    val verificationMethod: String,
    val groupAddress: String,
    val tokens: List<GenesisTokenDto> = emptyList(),
    val drops: List<GenesisDropDto> = emptyList(),
    val fetchedAt: String,
)

@Serializable
data class SkrLiquidDto(
    val raw: String,
    val skr: Double,
    val usd: Double? = null,
)

@Serializable
data class SkrPositionDto(
    val account: String,
    val guardianPool: String,
    val depositedSkr: Double,
    val currentSkr: Double,
    val yieldSkr: Double,
    val unstakingSkr: Double,
    val unstakeTimestamp: Long,
    val withdrawAvailableAt: String? = null,
)

@Serializable
data class SkrStakingDto(
    val program: String,
    val stakeConfig: String,
    val positions: List<SkrPositionDto> = emptyList(),
    val depositedSkr: Double,
    val currentSkr: Double,
    val earnedSkr: Double,
    val earnedUsdCurrentPrice: Double? = null,
    val unstakingSkr: Double,
    val cooldownHours: Int,
)

@Serializable
data class SkrEpochDto(
    val epoch: Long,
    val startAt: String,
    val endAt: String,
    val secondsActive: Long,
    val rewardSkr: Double,
    val priceUsd: Double? = null,
    val usdValue: Double? = null,
)

@Serializable
data class SkrYieldAttributionDto(
    val method: String,
    val complete: Boolean = false,
    val epochSeconds: Long = 172800,
    val epochs: List<SkrEpochDto> = emptyList(),
    val truncatedEpochs: Boolean = false,
    val positionsObserved: Int? = null,
    val positionCount: Int? = null,
)

@Serializable
data class SkrPanelDto(
    val walletAddress: String,
    val mint: String,
    val attribution: String,
    val liquid: SkrLiquidDto,
    val staking: SkrStakingDto,
    val yieldAttribution: SkrYieldAttributionDto? = null,
    val spotUsd: Double? = null,
    val fetchedAt: String,
)


@Serializable
data class SiwsNonceRequest(val walletAddress: String, val network: String)

@Serializable
data class SiwsNonceResponse(
    val nonce: String,
    val domain: String,
    val walletAddress: String,
    val message: String,
    val messageBase64: String,
    val issuedAt: String,
    val expiresAt: String,
)

@Serializable
data class SiwsVerifyRequest(
    val nonce: String,
    val walletAddress: String,
    val signedMessageBase64: String,
    val signatureBase64: String,
)

@Serializable
data class SiwsVerifyResponse(
    val verified: Boolean,
    val walletAddress: String,
    val domain: String,
    val sessionToken: String,
    val sessionExpiresAt: String,
)

@Serializable
data class PinRequest(val walletAddress: String, val mint: String, val pinned: Boolean)

@Serializable
data class WebhookSubscriptionRequest(val walletAddress: String, val network: String)

@Serializable
data class BurnPrepareRequest(
    val owner: String,
    val network: String,
    val tokenAccounts: List<String>,
    val allowNonZeroBurn: Boolean,
)

@Serializable
data class SellPrepareRequest(val owner: String, val network: String, val mint: String, val amountRaw: String, val tokenAccount: String)

@Serializable
data class SubmitTransactionRequest(val owner: String, val network: String, val transactionBase64: String)

@Serializable
data class SubmitTransactionResponse(val signature: String, val network: String)

@Serializable
data class ReceiptRequest(
    val signature: String,
    val owner: String,
    val network: String,
    val action: String,
    val accountsClosed: List<String>,
    val retainedHoldings: List<String>,
    val grossReclaimLamports: Long? = null,
)

@Serializable
data class ApiErrorBody(val error: ApiErrorDetail? = null)

@Serializable
data class ApiErrorDetail(val code: String? = null, val message: String? = null)
