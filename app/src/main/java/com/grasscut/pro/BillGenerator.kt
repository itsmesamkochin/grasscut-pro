package com.grasscut.pro

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

fun buildUpiUri(w: WorkLog, s: AppSettings): String {
    val pa = URLEncoder.encode(s.upiId.trim(), "UTF-8")
    val pn = URLEncoder.encode(s.bizName.ifBlank { "GrassCut Pro" }, "UTF-8")
    val am = w.totalAmount.roundToInt()
    val tn = URLEncoder.encode("GrassCut ${w.clientName}".take(40), "UTF-8")
    return "upi://pay?pa=$pa&pn=$pn&am=$am&cu=INR&tn=$tn"
}

fun formatWhatsAppNumber(rawPhone: String, countryCode: String): String {
    var digits = rawPhone.filter { it.isDigit() }
    if (digits.isEmpty()) return ""
    if (digits.startsWith("0")) digits = digits.drop(1)
    val cc = countryCode.filter { it.isDigit() }.ifBlank { "91" }
    return if (digits.length == 10) cc + digits else digits
}

fun buildBillText(w: WorkLog, s: AppSettings): String {
    val docType = if (w.isPaid) "PAYMENT RECEIPT" else "BILL / INVOICE"
    val code = w.id.toString().takeLast(4)
    val lines = mutableListOf(
        "*${s.bizName.ifBlank { "GrassCut Pro" }}*",
        "$docType #GC-$code",
        "-----------------------",
        "Payer: ${w.clientName}",
        "Date: ${w.date}",
        "Time: ${w.startTime} - ${w.endTime}"
    )
    if (w.pauseMinutes > 0) lines.add("Pause: ${w.pauseMinutes} mins")
    lines.add("Duration: ${formatDur(w.durationMinutes)} @ ${formatRs(w.ratePerHour)}/hr")
    if (w.extraAmount > 0.0 || w.discountAmount > 0.0) {
        lines.add("Work Charge: ${formatRs(w.baseAmount)}")
    }
    if (w.extraAmount > 0.0) {
        lines.add("${w.extraLabel.ifBlank { "Extra Charge" }}: +${formatRs(w.extraAmount)}")
    }
    if (w.discountAmount > 0.0) {
        lines.add("Discount: -${formatRs(w.discountAmount)}")
    }
    lines.add("*Total ${if (w.isPaid) "Paid" else "Due"}: ${formatRs(w.totalAmount)}*")
    if (s.upiId.isNotBlank() && !w.isPaid) {
        lines.add("-----------------------")
        lines.add("Pay via UPI: ${s.upiId}")
    }
    if (s.footer.isNotBlank()) lines.add("_${s.footer}_")
    return lines.joinToString("\n")
}

fun generateQrBitmap(content: String, sizePx: Int = 420, darkColor: Int = 0xFF000000.toInt()): Bitmap? {
    return try {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            for (x in 0 until sizePx) {
                pixels[y * sizePx + x] = if (matrix[x, y]) darkColor else 0xFFFFFFFF.toInt()
            }
        }
        bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        bmp
    } catch (_: Exception) {
        null
    }
}

fun renderBillBitmap(w: WorkLog, s: AppSettings, palette: AppPalette): Bitmap {
    val showQr = s.upiId.isNotBlank() && !w.isPaid
    val rows = mutableListOf<Pair<String, String>>(
        "Payer / Plot" to w.clientName,
        "Date" to w.date,
        "Work Time" to "${w.startTime} - ${w.endTime}"
    )
    if (w.pauseMinutes > 0) rows.add("Pause" to "${w.pauseMinutes} mins")
    rows.add("Duration" to "${formatDur(w.durationMinutes)} @ ${formatRs(w.ratePerHour)}/hr")
    if (w.extraAmount > 0.0 || w.discountAmount > 0.0) rows.add("Work Charge" to formatRs(w.baseAmount))
    if (w.extraAmount > 0.0) rows.add(w.extraLabel.ifBlank { "Extra Charge" } to "+${formatRs(w.extraAmount)}")
    if (w.discountAmount > 0.0) rows.add("Discount" to "-${formatRs(w.discountAmount)}")
    if (w.notes.isNotBlank()) rows.add("Notes" to w.notes)

    val width = 760
    val height = 430 + rows.size * 46 + (if (showQr) 360 else 80)
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val bgColor = when (palette.id) {
        "bw" -> 0xFF000000.toInt()
        "red" -> 0xFF050202.toInt()
        "glass" -> 0xFF040915.toInt()
        else -> 0xFF030704.toInt()
    }
    val cardColor = when (palette.id) {
        "bw" -> 0xFF111111.toInt()
        "red" -> 0xFF16090A.toInt()
        "glass" -> 0xFF111C2E.toInt()
        else -> 0xFF0C1C12.toInt()
    }
    val borderColor = when (palette.id) {
        "bw" -> 0x66FFFFFF
        "red" -> 0x7AF87171
        "glass" -> 0x73BAE6FD
        else -> 0x734ADE80
    }
    val accentColor = when (palette.id) {
        "bw" -> 0xFFFFFFFF.toInt()
        "red" -> 0xFFF87171.toInt()
        "glass" -> 0xFF7DD3FC.toInt()
        else -> 0xFF4ADE80.toInt()
    }
    val mutedColor = when (palette.id) {
        "bw" -> 0xFF8E8E93.toInt()
        "red" -> 0xFF9E8082.toInt()
        "glass" -> 0xFF94A3B8.toInt()
        else -> 0xFF7C9484.toInt()
    }
    val pendingColor = if (palette.id == "bw") 0xFFD4D4D8.toInt() else 0xFFFBBF24.toInt()

    canvas.drawColor(bgColor)

    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    val cardRect = RectF(36f, 36f, width - 36f, height - 36f)
    canvas.drawRoundRect(cardRect, 32f, 32f, cardPaint)
    canvas.drawRoundRect(cardRect, 32f, 32f, strokePaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 32f
        typeface = Typeface.DEFAULT_BOLD
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 19f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    val code = w.id.toString().takeLast(4)
    val prefix = if (w.isPaid) "RECEIPT" else "BILL"
    canvas.drawText(s.bizName.ifBlank { "GrassCut Pro" }.take(24), 72f, 98f, titlePaint)
    val subText = "$prefix #GC-$code" + if (s.phone.isNotBlank()) "  •  ${s.phone}" else ""
    canvas.drawText(subText, 72f, 128f, subPaint)

    // Status Pill
    val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (w.isPaid) (accentColor and 0x00FFFFFF) or 0x33000000 else 0x33FBBF24
    }
    val pillRect = RectF(width - 204f, 70f, width - 70f, 114f)
    canvas.drawRoundRect(pillRect, 22f, 22f, pillBg)
    val pillTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (w.isPaid) accentColor else pendingColor
        textSize = 18f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(if (w.isPaid) "● PAID" else "○ UNPAID", pillRect.centerX(), 99f, pillTxt)

    // Hero Amount
    val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 17f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(if (w.isPaid) "AMOUNT PAID" else "BILL AMOUNT DUE", width / 2f, 200f, lblPaint)

    val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 70f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(formatRs(w.totalAmount), width / 2f, 272f, amtPaint)

    // Perforated tear line + side notches
    val tearY = 318f
    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        strokeWidth = 2.5f
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }
    canvas.drawLine(64f, tearY, width - 64f, tearY, dashPaint)
    val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    canvas.drawCircle(36f, tearY, 18f, notchPaint)
    canvas.drawCircle(width - 36f, tearY, 18f, notchPaint)

    // Rows
    val kPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 22f
    }
    val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 22f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.RIGHT
    }
    var y = tearY + 50f
    rows.forEach { (k, v) ->
        canvas.drawText(k, 74f, y, kPaint)
        canvas.drawText(v.take(30), width - 74f, y, vPaint)
        y += 46f
    }

    // UPI QR Box
    if (showQr) {
        val qrY = y + 12f
        val qrBox = RectF((width - 304f) / 2f, qrY, (width + 304f) / 2f, qrY + 306f)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        canvas.drawRoundRect(qrBox, 22f, 22f, whitePaint)

        val qrBmp = generateQrBitmap(buildUpiUri(w, s), 216, palette.qrInkHex)
        if (qrBmp != null) {
            canvas.drawBitmap(qrBmp, (width - 216f) / 2f, qrY + 18f, null)
        }
        val upiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.qrInkHex
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(s.upiId, width / 2f, qrY + 262f, upiPaint)
        val appPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4B5563.toInt()
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("GPay • PhonePe • Paytm • BHIM UPI", width / 2f, qrY + 288f, appPaint)
    }

    if (s.footer.isNotBlank()) {
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(s.footer.take(54), width / 2f, height - 56f, footPaint)
    }

    return bmp
}

fun shareBillPng(context: Context, w: WorkLog, s: AppSettings, palette: AppPalette) {
    val bmp = renderBillBitmap(w, s, palette)
    val dir = File(context.cacheDir, "bills").apply { mkdirs() }
    val file = File(dir, "GrassCut_Bill_${w.id.toString().takeLast(4)}.png")
    FileOutputStream(file).use { out ->
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, buildBillText(w, s))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Bill PNG"))
}

fun saveBillPngToGallery(context: Context, w: WorkLog, s: AppSettings, palette: AppPalette): Boolean {
    return try {
        val bmp = renderBillBitmap(w, s, palette)
        val fileName = "GrassCut_Bill_${w.id.toString().takeLast(4)}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GrassCutPro")
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        true
    } catch (_: Exception) {
        false
    }
}

fun openWhatsAppBill(context: Context, w: WorkLog, s: AppSettings, phoneOverride: String = w.phone): Boolean {
    val num = formatWhatsAppNumber(phoneOverride, s.countryCode)
    if (num.isEmpty()) return false
    val text = URLEncoder.encode(buildBillText(w, s), "UTF-8")
    val url = "https://wa.me/$num?text=$text"
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
    return true
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareFileText(context: Context, fileName: String, content: String, mimeType: String) {
    val dir = File(context.cacheDir, "backups").apply { mkdirs() }
    val file = File(dir, fileName)
    file.writeText(content)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Export $fileName"))
}

suspend fun sendWebhookReceipt(w: WorkLog, s: AppSettings): Boolean = withContext(Dispatchers.IO) {
    if (s.waWebhook.isBlank() || w.phone.isBlank()) return@withContext false
    try {
        val conn = (URL(s.waWebhook).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 8000
            readTimeout = 8000
            doOutput = true
        }
        val payload = JSONObject().apply {
            put("receiptId", "GC-${w.id.toString().takeLast(4)}")
            put("businessName", s.bizName)
            put("client", w.clientName)
            put("whatsappNumber", formatWhatsAppNumber(w.phone, s.countryCode))
            put("date", w.date)
            put("startTime", w.startTime)
            put("endTime", w.endTime)
            put("durationText", formatDur(w.durationMinutes))
            put("totalAmount", w.totalAmount)
            put("status", if (w.isPaid) "PAID" else "UNPAID")
            put("upiId", s.upiId)
            put("messageText", buildBillText(w, s))
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val ok = conn.responseCode in 200..299
        conn.disconnect()
        ok
    } catch (_: Exception) {
        false
    }
}
