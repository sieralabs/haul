package com.sieralabs.haul.ui.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.sieralabs.haul.data.api.ReceiptDto
import java.io.File
import java.io.FileOutputStream

private const val CARD_WIDTH = 1080
private const val CARD_HEIGHT = 1350

private fun textPaint(color: Int, size: Float, bold: Boolean = false): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    textSize = size
    typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
}

private fun shortSignature(value: String): String = if (value.length <= 20) value else value.take(10) + "…" + value.takeLast(10)

private fun solText(lamports: Long?): String = lamports?.let {
    val value = it / 1_000_000_000.0
    "%.6f".format(value).trimEnd('0').trimEnd('.') + " SOL"
} ?: "Pending"

private fun drawPill(canvas: Canvas, text: String, x: Float, y: Float, color: Int) {
    val textPaint = textPaint(color, 25f, true)
    val width = textPaint.measureText(text) + 44f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        alpha = 28
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        alpha = 92
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    val rect = RectF(x, y, x + width, y + 46f)
    canvas.drawRoundRect(rect, 23f, 23f, fill)
    canvas.drawRoundRect(rect, 23f, 23f, stroke)
    canvas.drawText(text, x + 22f, y + 32f, textPaint)
}

private fun drawMetric(canvas: Canvas, label: String, value: String, x: Float, y: Float) {
    canvas.drawText(label.uppercase(), x, y, textPaint(Color.rgb(101, 115, 134), 24f, true))
    canvas.drawText(value, x, y + 46f, textPaint(Color.rgb(243, 247, 251), 38f, true))
}

private fun shareReceiptImageOrThrow(context: Context, receipt: ReceiptDto) {
    val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(),
            intArrayOf(Color.rgb(3, 5, 11), Color.rgb(10, 24, 38), Color.rgb(5, 7, 13)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), background)

    val mintGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
            900f, 120f, 420f,
            intArrayOf(Color.argb(64, 66, 232, 180), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(900f, 120f, 420f, mintGlow)
    val goldGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
            90f, 1140f, 520f,
            intArrayOf(Color.argb(52, 243, 199, 107), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(90f, 1140f, 520f, goldGlow)

    val card = RectF(62f, 74f, CARD_WIDTH - 62f, CARD_HEIGHT - 74f)
    val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 10, 15, 26) }
    val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(82, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    canvas.drawRoundRect(card, 56f, 56f, cardFill)
    canvas.drawRoundRect(card, 56f, 56f, cardStroke)

    val mint = Color.rgb(66, 232, 180)
    val gold = Color.rgb(243, 199, 107)
    val muted = Color.rgb(154, 169, 187)

    val isSale = receipt.action == "sell"
    val title = if (isSale) "Haul sale receipt" else "Haul cleanup receipt"
    val subtitle = when {
        receipt.status == "pending" -> "Transaction is awaiting confirmation"
        receipt.status == "expired" -> "Transaction needs reconciliation"
        receipt.status == "failed" -> "Chain execution failed"
        isSale -> "Net sale result in your wallet"
        else -> "Rent returned to your wallet"
    }
    val resultLabel = when (receipt.status) {
        "confirmed" -> if (isSale) "chain-verified net sale result" else "chain-verified cleanup proceeds"
        "failed" -> "chain-verified net fee impact"
        "expired" -> "unresolved transaction outcome"
        else -> "unconfirmed wallet result"
    }
    drawPill(canvas, if (receipt.status == "confirmed") "CONFIRMED ON SOLANA" else receipt.status.uppercase(), 112f, 126f, if (receipt.status == "confirmed") mint else gold)
    canvas.drawText(title, 112f, 252f, textPaint(Color.rgb(243, 247, 251), 56f, true))
    canvas.drawText(subtitle, 112f, 302f, textPaint(muted, 28f))

    canvas.drawText(receipt.confirmedNetSol?.let { "%.6f SOL".format(it) } ?: solText(receipt.confirmedNetLamports), 112f, 444f, textPaint(if (receipt.status == "failed") gold else mint, 92f, true))
    canvas.drawText(resultLabel, 112f, 500f, textPaint(muted, 28f))

    val divider = Paint().apply { color = Color.argb(42, 255, 255, 255); strokeWidth = 2f }
    canvas.drawLine(112f, 552f, CARD_WIDTH - 112f, 552f, divider)

    drawMetric(canvas, "network fee", receipt.feeLamports?.let { solText(it) } ?: "—", 112f, 630f)
    drawMetric(canvas, if (receipt.status == "confirmed") "accounts closed" else "closures reported", receipt.accountsClosed.size.toString(), 502f, 630f)
    drawMetric(canvas, "action", receipt.action.replace('-', ' ').uppercase(), 112f, 756f)
    drawMetric(canvas, "network", receipt.network.uppercase(), 502f, 756f)

    canvas.drawText("TRANSACTION", 112f, 900f, textPaint(Color.rgb(101, 115, 134), 24f, true))
    canvas.drawText(shortSignature(receipt.signature), 112f, 950f, textPaint(Color.rgb(243, 247, 251), 34f, true))
    val explorerDisplay = "explorer.solana.com/tx/" + shortSignature(receipt.signature) + if (receipt.network == "devnet") "?cluster=devnet" else ""
    canvas.drawText(explorerDisplay, 112f, 1002f, textPaint(mint, 23f))

    val footerY = 1128f
    val logoRect = RectF(112f, footerY - 40f, 184f, footerY + 32f)
    val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 66, 232, 180) }
    canvas.drawRoundRect(logoRect, 36f, 36f, logoPaint)
    canvas.drawText("H", 137f, footerY + 10f, textPaint(mint, 48f, true))
    canvas.drawText("Haul", 216f, footerY - 2f, textPaint(Color.rgb(243, 247, 251), 34f, true))
    canvas.drawText("Seeker inbox • verifiable receipts", 216f, footerY + 34f, textPaint(muted, 24f))
    canvas.drawText("Data by CoinGecko API", 112f, CARD_HEIGHT - 120f, textPaint(Color.rgb(101, 115, 134), 22f))

    val directory = File(context.cacheDir, "receipts").apply { mkdirs() }
    val file = File(directory, "haul-receipt-${receipt.signature.take(12)}.png")
    FileOutputStream(file).use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, output) }
    bitmap.recycle()

    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val amount = receipt.confirmedNetSol?.let { "%.6f SOL net wallet change".format(it) } ?: "transaction confirmation pending"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "Haul cleanup receipt: $amount. ${receipt.explorerUrl}\nData by CoinGecko API")
        clipData = ClipData.newUri(context.contentResolver, "Haul cleanup receipt", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share cleanup receipt"))
}


private fun shareReceiptText(context: Context, receipt: ReceiptDto) {
    val amount = receipt.confirmedNetSol?.let { "%.6f SOL net wallet change".format(it) } ?: "transaction confirmation pending"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "Haul ${receipt.action} receipt: $amount. Tx ${receipt.signature}. ${receipt.explorerUrl}\nData by CoinGecko API")
    }
    context.startActivity(Intent.createChooser(intent, "Share receipt"))
}

fun shareReceiptImage(context: Context, receipt: ReceiptDto) {
    try {
        shareReceiptImageOrThrow(context, receipt)
    } catch (_: Exception) {
        runCatching { shareReceiptText(context, receipt) }
    }
}
