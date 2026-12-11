package com.sieralabs.haul.ui.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.sieralabs.haul.R
import com.sieralabs.haul.data.api.ReceiptDto
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

internal const val RECEIPT_CARD_WIDTH = 1080
internal const val RECEIPT_CARD_HEIGHT = 1350

private fun loadTypeface(context: Context, fontRes: Int, fallback: Typeface, bold: Boolean = false): Typeface {
    val loaded = runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull() ?: fallback
    return if (bold) Typeface.create(loaded, Typeface.BOLD) else loaded
}

private fun textPaint(color: Int, size: Float, typeface: Typeface): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    textSize = size
    this.typeface = typeface
}

private fun shortSignature(value: String): String =
    if (value.length <= 22) value else value.take(11) + "…" + value.takeLast(11)

private fun solText(lamports: Long?): String = lamports?.let {
    String.format(Locale.US, "%.6f SOL", it / 1_000_000_000.0)
} ?: "Pending"

private fun heroAmountText(receipt: ReceiptDto): String {
    val netSol = receipt.confirmedNetSol ?: receipt.confirmedNetLamports?.let { it / 1_000_000_000.0 }
    if (netSol == null) return "Pending"
    val sign = if (netSol >= 0.0) "+" else ""
    return "$sign${String.format(Locale.US, "%.6f SOL", netSol)}"
}

private fun closuresLabel(receipt: ReceiptDto): String = when {
    receipt.status == "confirmed" && !receipt.detailsRedacted -> "closed"
    receipt.status == "failed" -> "verified closures"
    else -> "requested closures"
}

private fun closuresMetricLabel(receipt: ReceiptDto): String = when {
    receipt.status == "confirmed" && !receipt.detailsRedacted -> "Accounts Closed"
    receipt.status == "failed" -> "Verified Closures"
    else -> "Requested Closures"
}

private fun drawPill(canvas: Canvas, text: String, x: Float, y: Float, color: Int, monoBold: Typeface) {
    val paint = textPaint(color, 24f, monoBold)
    val width = paint.measureText(text) + 46f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        alpha = 34
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        alpha = 110
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    val rect = RectF(x, y, x + width, y + 48f)
    canvas.drawRoundRect(rect, 24f, 24f, fill)
    canvas.drawRoundRect(rect, 24f, 24f, stroke)
    canvas.drawText(text, x + 23f, y + 33f, paint)
}

private fun drawMetric(
    canvas: Canvas,
    label: String,
    value: String,
    x: Float,
    y: Float,
    valueColor: Int,
    labelTypeface: Typeface,
    monoBold: Typeface,
) {
    canvas.drawText(label.uppercase(), x, y, textPaint(Color.rgb(107, 119, 141), 22f, labelTypeface))
    canvas.drawText(value, x, y + 46f, textPaint(valueColor, 36f, monoBold))
}

/**
 * Renders a flagship Seeker obsidian & brushed-titanium 1080x1350 PNG receipt card.
 */
fun renderReceiptBitmap(context: Context, receipt: ReceiptDto): Bitmap {
    val bitmap = Bitmap.createBitmap(RECEIPT_CARD_WIDTH, RECEIPT_CARD_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val displayBold = loadTypeface(context, R.font.space_grotesk, Typeface.SANS_SERIF, bold = true)
    val bodyRegular = loadTypeface(context, R.font.plus_jakarta_sans, Typeface.SANS_SERIF, bold = false)
    val bodyBold = loadTypeface(context, R.font.plus_jakarta_sans, Typeface.SANS_SERIF, bold = true)
    val monoBold = loadTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE, bold = true)
    val monoRegular = loadTypeface(context, R.font.jetbrains_mono, Typeface.MONOSPACE, bold = false)

    val obsidian = Color.rgb(9, 12, 18) // #090C12
    val titaniumBase = Color.rgb(17, 22, 34) // #111622
    val titaniumElevated = Color.rgb(23, 29, 44) // #171D2C
    val emerald = Color.rgb(20, 241, 149) // #14F195
    val amber = Color.rgb(245, 185, 66) // #F5B942
    val crimson = Color.rgb(255, 92, 108) // #FF5C6C
    val textPrimary = Color.rgb(244, 247, 251)
    val textSecondary = Color.rgb(160, 174, 192)
    val textMuted = Color.rgb(107, 119, 141)

    // Obsidian background
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, RECEIPT_CARD_WIDTH.toFloat(), RECEIPT_CARD_HEIGHT.toFloat(),
            intArrayOf(obsidian, Color.rgb(13, 18, 29), obsidian),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, RECEIPT_CARD_WIDTH.toFloat(), RECEIPT_CARD_HEIGHT.toFloat(), bgPaint)

    // Atmospheric emerald & warm amber hardware glows
    val emeraldGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            920f, 140f, 440f,
            intArrayOf(Color.argb(66, 20, 241, 149), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(920f, 140f, 440f, emeraldGlow)

    val amberGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            120f, 1180f, 460f,
            intArrayOf(Color.argb(42, 245, 185, 66), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(120f, 1180f, 460f, amberGlow)

    // Outer brushed-titanium glass card
    val cardRect = RectF(58f, 68f, RECEIPT_CARD_WIDTH - 58f, RECEIPT_CARD_HEIGHT - 68f)
    val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
            intArrayOf(titaniumElevated, titaniumBase),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
            intArrayOf(Color.argb(120, 20, 241, 149), Color.argb(40, 255, 255, 255), Color.argb(72, 255, 255, 255)),
            null,
            Shader.TileMode.CLAMP,
        )
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    canvas.drawRoundRect(cardRect, 48f, 48f, cardFill)
    canvas.drawRoundRect(cardRect, 48f, 48f, cardBorder)

    val isSale = receipt.action == "sell"
    val statusColor = when (receipt.status) {
        "confirmed" -> emerald
        "failed" -> crimson
        else -> amber
    }
    val statusLabel = if (receipt.status == "confirmed") "CONFIRMED ON SOLANA" else receipt.status.uppercase()
    drawPill(canvas, statusLabel, 110f, 126f, statusColor, monoBold)
    drawPill(canvas, receipt.network.uppercase(), 760f, 126f, if (receipt.network == "devnet") amber else emerald, monoBold)

    val title = if (isSale) "Haul Sale Receipt" else "Haul Cleanup Receipt"
    val subtitle = when {
        receipt.status == "pending" -> "Awaiting onchain confirmation"
        receipt.status == "expired" -> "Pending reconciliation"
        receipt.status == "failed" -> "Onchain execution failed"
        isSale -> "Chain-reconciled Jupiter exact-size swap"
        else -> "Chain-reconciled token rent reclaimed"
    }
    canvas.drawText(title, 110f, 254f, textPaint(textPrimary, 54f, displayBold))
    canvas.drawText(subtitle, 110f, 304f, textPaint(textSecondary, 28f, bodyRegular))

    // Hero SOL Reclaimed Panel
    val heroPanel = RectF(106f, 348f, RECEIPT_CARD_WIDTH - 106f, 548f)
    val heroPanelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 9, 12, 18) }
    val heroPanelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 20, 241, 149)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    canvas.drawRoundRect(heroPanel, 30f, 30f, heroPanelFill)
    canvas.drawRoundRect(heroPanel, 30f, 30f, heroPanelBorder)

    val heroLabel = when {
        receipt.status == "failed" -> "NET WALLET DELTA"
        isSale -> "NET SWAP RESULT"
        else -> "SOL RECLAIMED"
    }
    canvas.drawText(heroLabel, 144f, 404f, textPaint(textMuted, 22f, bodyBold))
    canvas.drawText(heroAmountText(receipt), 144f, 496f, textPaint(statusColor, 82f, monoBold))

    // Itemized Metrics Grid
    val dividerPaint = Paint().apply { color = Color.argb(36, 255, 255, 255); strokeWidth = 2f }
    canvas.drawLine(110f, 594f, RECEIPT_CARD_WIDTH - 110f, 594f, dividerPaint)

    drawMetric(canvas, "Fee Paid", receipt.feeLamports?.let { solText(it) } ?: "—", 110f, 662f, amber, bodyBold, monoBold)
    drawMetric(canvas, closuresMetricLabel(receipt), receipt.accountsClosed.size.toString(), 570f, 662f, textPrimary, bodyBold, monoBold)
    drawMetric(canvas, "Retained Assets", receipt.retainedHoldings.size.toString(), 110f, 796f, textPrimary, bodyBold, monoBold)
    drawMetric(canvas, "Action", receipt.action.replace('-', ' ').uppercase(), 570f, 796f, emerald, bodyBold, monoBold)

    canvas.drawLine(110f, 892f, RECEIPT_CARD_WIDTH - 110f, 892f, dividerPaint)

    canvas.drawText("SOLANA TRANSACTION SIGNATURE", 110f, 948f, textPaint(textMuted, 22f, bodyBold))
    canvas.drawText(shortSignature(receipt.signature), 110f, 1000f, textPaint(textPrimary, 33f, monoBold))
    val explorerDisplay = "explorer.solana.com/tx/" + shortSignature(receipt.signature) + if (receipt.network == "devnet") "?cluster=devnet" else ""
    canvas.drawText(explorerDisplay, 110f, 1048f, textPaint(emerald, 22f, monoRegular))

    // Brand Footer + CoinGecko Attribution
    val footerY = 1152f
    val monogram = RectF(110f, footerY - 40f, 182f, footerY + 32f)
    val logoBitmap = runCatching {
        android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.img_haul_enterprise_logo_1796986356364)
    }.getOrNull()
    val monogramStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 20, 241, 149)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    if (logoBitmap != null) {
        val saveCount = canvas.save()
        val clipPath = android.graphics.Path().apply { addRoundRect(monogram, 18f, 18f, android.graphics.Path.Direction.CW) }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(logoBitmap, null, monogram, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restoreToCount(saveCount)
        canvas.drawRoundRect(monogram, 18f, 18f, monogramStroke)
        logoBitmap.recycle()
    } else {
        val monogramFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(44, 20, 241, 149) }
        canvas.drawRoundRect(monogram, 20f, 20f, monogramFill)
        canvas.drawRoundRect(monogram, 20f, 20f, monogramStroke)
        canvas.drawText("H", 132f, footerY + 11f, textPaint(emerald, 46f, displayBold))
    }
    canvas.drawText("Haul", 206f, footerY - 2f, textPaint(textPrimary, 34f, displayBold))
    canvas.drawText("Seeker Vault Inbox • Verifiable Onchain Receipts", 206f, footerY + 32f, textPaint(textSecondary, 22f, bodyRegular))

    canvas.drawText("Data by CoinGecko API", 110f, RECEIPT_CARD_HEIGHT - 104f, textPaint(textMuted, 22f, bodyRegular))

    return bitmap
}

private fun shareReceiptImageOrThrow(context: Context, receipt: ReceiptDto) {
    val bitmap = renderReceiptBitmap(context, receipt)
    val directory = File(context.cacheDir, "receipts").apply { mkdirs() }
    val file = File(directory, "haul-receipt-${receipt.signature.take(12)}.png")
    FileOutputStream(file).use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, output) }
    bitmap.recycle()

    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val summary = "${heroAmountText(receipt)} (${receipt.accountsClosed.size} ${closuresLabel(receipt)}, ${receipt.retainedHoldings.size} retained)"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            "Haul ${receipt.action} receipt: $summary\n${receipt.explorerUrl}\nData by CoinGecko API",
        )
        clipData = ClipData.newUri(context.contentResolver, "Haul cleanup receipt", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Haul Receipt"))
}

private fun shareReceiptText(context: Context, receipt: ReceiptDto) {
    val summary = "${heroAmountText(receipt)} (${receipt.accountsClosed.size} ${closuresLabel(receipt)})"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Haul ${receipt.action} receipt: $summary\nTx: ${receipt.signature}\n${receipt.explorerUrl}\nData by CoinGecko API",
        )
    }
    context.startActivity(Intent.createChooser(intent, "Share Haul Receipt"))
}

fun shareReceiptImage(context: Context, receipt: ReceiptDto) {
    try {
        shareReceiptImageOrThrow(context, receipt)
    } catch (_: Exception) {
        runCatching { shareReceiptText(context, receipt) }
    }
}
