package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.EventEntity
import com.example.data.local.ParticipantEntity
import com.example.data.local.PaymentEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

object Formatters {
    private val currencyFormat = NumberFormat.getNumberInstance(Locale("in", "ID"))
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("in", "ID"))
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale("in", "ID"))
    private val fullDateUtcFormat = SimpleDateFormat("dd MMMM yyyy", Locale("in", "ID")).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun rupiah(amount: Long): String = "Rp ${currencyFormat.format(amount)}"
    fun dateTime(millis: Long): String = dateTimeFormat.format(Date(millis))
    fun timeOnly(millis: Long): String = timeFormat.format(Date(millis))
    fun fullDateUtc(utcMillis: Long): String = fullDateUtcFormat.format(Date(utcMillis))
}

object QrBitmapGenerator {
    fun generate(
        content: String,
        sizePx: Int = 512,
        darkColor: Int = Color.parseColor("#0B1F3A"),
        lightColor: Int = Color.WHITE
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (bitMatrix[x, y]) darkColor else lightColor
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }
}

object QrImageDecoder {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    fun decodeYuvBytes(
        yuvData: ByteArray,
        width: Int,
        height: Int
    ): String? {
        return try {
            val source = PlanarYUVLuminanceSource(
                yuvData, width, height, 0, 0, width, height, false
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            reader.decodeWithState(binaryBitmap).text
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    fun decodeFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return null
                val scaled = if (bmp.width > 1000 || bmp.height > 1000) {
                    Bitmap.createScaledBitmap(bmp, 800, 800, true)
                } else bmp
                val w = scaled.width
                val h = scaled.height
                val pixels = IntArray(w * h)
                scaled.getPixels(pixels, 0, w, 0, 0, w, h)
                val source = RGBLuminanceSource(w, h, pixels)
                val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
                reader.decodeWithState(binaryBitmap).text
            }
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
        }
    }
}

object DigitalCardRenderer {
    fun renderCardBitmap(
        context: Context,
        participant: ParticipantEntity,
        event: EventEntity?
    ): Bitmap {
        val width = 1080
        val height = 1620
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val navyDeep = Color.parseColor("#0B1F3A")
        val navyMid = Color.parseColor("#14345E")
        val gold = Color.parseColor("#D4AF37")
        val goldLight = Color.parseColor("#F6E7B4")
        val white = Color.WHITE
        val slateText = Color.parseColor("#486581")

        // Background
        canvas.drawColor(Color.parseColor("#F5F7FB"))

        // Card outer white surface
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = white }
        val cardRect = RectF(48f, 48f, width - 48f, height - 48f)
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        // Gold border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, borderPaint)

        // Top Navy Header Banner
        val headerPath = Path().apply {
            addRoundRect(
                RectF(48f, 48f, width - 48f, 410f),
                floatArrayOf(48f, 48f, 48f, 48f, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 48f, width.toFloat(), 410f,
                navyDeep, navyMid, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(headerPath, headerPaint)

        // Gold accent stripe under header
        val stripePaint = Paint().apply { color = gold }
        canvas.drawRect(48f, 404f, width - 48f, 416f, stripePaint)

        // Header Text
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldLight
            textSize = 34f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("KARTU PESERTA DIGITAL REUNI", width / 2f, 130f, titlePaint)

        val eventNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 44f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val eventName = (event?.name ?: "Reuni Akbar Alumni").take(34)
        canvas.drawText(eventName, width / 2f, 200f, eventNamePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${event?.dateText ?: "-"}  •  ${(event?.location ?: "-").take(36)}", width / 2f, 258f, subPaint)

        // Avatar circle overlapping header
        val avatarCenterY = 415f
        val avatarRadius = 116f
        val avatarBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navyDeep }
        canvas.drawCircle(width / 2f, avatarCenterY, avatarRadius + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold })
        canvas.drawCircle(width / 2f, avatarCenterY, avatarRadius, avatarBgPaint)

        var drewPhoto = false
        if (!participant.photoUri.isNullOrBlank()) {
            try {
                context.contentResolver.openInputStream(Uri.parse(participant.photoUri))?.use { stream ->
                    val rawBmp = BitmapFactory.decodeStream(stream)
                    if (rawBmp != null) {
                        val size = (avatarRadius * 2).toInt()
                        val scaled = Bitmap.createScaledBitmap(rawBmp, size, size, true)
                        val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                        val matrix = Matrix()
                        matrix.setTranslate(width / 2f - avatarRadius, avatarCenterY - avatarRadius)
                        shader.setLocalMatrix(matrix)
                        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
                        canvas.drawCircle(width / 2f, avatarCenterY, avatarRadius, photoPaint)
                        drewPhoto = true
                    }
                }
            } catch (_: Exception) {
                drewPhoto = false
            }
        }
        if (!drewPhoto) {
            val initials = participant.fullName.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
                .ifBlank { "AL" }
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = goldLight
                textSize = 84f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(initials, width / 2f, avatarCenterY + 28f, initPaint)
        }

        // Participant Name & Reg No
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyDeep
            textSize = 52f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(participant.fullName.take(28), width / 2f, 615f, namePaint)

        val regPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 32f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(participant.registrationNumber, width / 2f, 672f, regPaint)

        // Category Pill
        val pillRect = RectF(width / 2f - 200f, 706f, width / 2f + 200f, 774f)
        canvas.drawRoundRect(pillRect, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navyDeep })
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldLight
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${participant.categoryName.uppercase()} • ANGKATAN ${participant.batch}", width / 2f, 750f, pillTextPaint)

        // Info Grid Box
        val infoBox = RectF(100f, 815f, width - 100f, 965f)
        canvas.drawRoundRect(infoBox, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") })
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 24f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyDeep
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("NIA / Jurusan", 136f, 862f, labelPaint)
        canvas.drawText("${participant.alumniIdNumber.ifBlank { "-" }} (${participant.classOrMajor.ifBlank { "Alumni" }})", 136f, 904f, valuePaint)

        canvas.drawText("Status Pembayaran", width / 2f + 40f, 862f, labelPaint)
        val payLabel = runCatching { PaymentStatus.valueOf(participant.paymentStatus).label }.getOrDefault(participant.paymentStatus)
        canvas.drawText(payLabel, width / 2f + 40f, 904f, valuePaint)

        // QR Code Frame
        val qrSize = 440
        val qrBmp = QrBitmapGenerator.generate(participant.qrToken, qrSize)
        val qrLeft = (width - qrSize) / 2f
        val qrTop = 1005f
        val qrFrame = RectF(qrLeft - 20f, qrTop - 20f, qrLeft + qrSize + 20f, qrTop + qrSize + 20f)
        canvas.drawRoundRect(qrFrame, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
        })
        canvas.drawRoundRect(qrFrame, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 4f
        })
        canvas.drawBitmap(qrBmp, qrLeft, qrTop, null)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Tunjukkan QR Code ini kepada Petugas Meja Registrasi", width / 2f, 1510f, footerPaint)
        canvas.drawText("Token terenkripsi • Antrean #${participant.queueNumber}", width / 2f, 1546f, footerPaint)

        return bitmap
    }
}

object ReportExporter {

    fun saveCardPngToCache(
        context: Context,
        participant: ParticipantEntity,
        event: EventEntity?
    ): File {
        val bmp = DigitalCardRenderer.renderCardBitmap(context, participant, event)
        val file = File(context.cacheDir, "Kartu_${participant.registrationNumber}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    fun exportSingleCardPdf(
        context: Context,
        participant: ParticipantEntity,
        event: EventEntity?
    ): File {
        val bmp = DigitalCardRenderer.renderCardBitmap(context, participant, event)
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val destRect = RectF(48f, 40f, 547f, 788f)
        page.canvas.drawBitmap(bmp, null, destRect, null)
        pdf.finishPage(page)

        val file = File(context.cacheDir, "Kartu_${participant.registrationNumber}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportBulkCardsPdf(
        context: Context,
        participants: List<ParticipantEntity>,
        event: EventEntity?
    ): File {
        val pdf = PdfDocument()
        val chunked = participants.chunked(4)
        chunked.forEachIndexed { pageIndex, group ->
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageIndex + 1).create()
            val page = pdf.startPage(pageInfo)
            val positions = listOf(
                RectF(24f, 24f, 285f, 412f),
                RectF(310f, 24f, 571f, 412f),
                RectF(24f, 428f, 285f, 816f),
                RectF(310f, 428f, 571f, 816f)
            )
            group.forEachIndexed { idx, p ->
                val bmp = DigitalCardRenderer.renderCardBitmap(context, p, event)
                page.canvas.drawBitmap(bmp, null, positions[idx], null)
            }
            pdf.finishPage(page)
        }
        val file = File(context.cacheDir, "Kartu_Massal_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportParticipantsCsv(
        context: Context,
        participants: List<ParticipantEntity>,
        fileName: String = "Data_Peserta_Reuni.csv"
    ): File {
        val file = File(context.cacheDir, fileName)
        val sb = StringBuilder()
        sb.append("\uFEFF") // UTF-8 BOM for Excel compatibility
        sb.appendLine("No Registrasi,Nama Lengkap,NIA,Angkatan,Tahun Lulus,Jurusan,WhatsApp,Email,Instansi/Pekerjaan,Kategori,Status Pembayaran,Status Kehadiran,Antrean")
        participants.forEach { p ->
            val pay = runCatching { PaymentStatus.valueOf(p.paymentStatus).label }.getOrDefault(p.paymentStatus)
            val att = runCatching { AttendanceStatus.valueOf(p.attendanceStatus).label }.getOrDefault(p.attendanceStatus)
            sb.appendLine(
                listOf(
                    p.registrationNumber, p.fullName, p.alumniIdNumber, p.batch, p.graduationYear,
                    p.classOrMajor, p.whatsappNumber, p.email, p.organizationOrJob, p.categoryName,
                    pay, att, p.queueNumber.toString()
                ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportPaymentsCsv(
        context: Context,
        payments: List<PaymentEntity>,
        fileName: String = "Laporan_Pembayaran_Reuni.csv"
    ): File {
        val file = File(context.cacheDir, fileName)
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.appendLine("No Registrasi,Nama Peserta,Kategori,Nominal,Metode,Status,Verifikator,Catatan,Tanggal")
        payments.forEach { p ->
            val st = runCatching { PaymentStatus.valueOf(p.status).label }.getOrDefault(p.status)
            val mt = runCatching { PaymentMethod.valueOf(p.method).label }.getOrDefault(p.method)
            sb.appendLine(
                listOf(
                    p.registrationNumber, p.participantName, p.categoryName, p.amount.toString(),
                    mt, st, p.verifiedByName ?: "-", p.notes, Formatters.dateTime(p.createdAt)
                ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportTablePdf(
        context: Context,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        fileName: String
    ): File {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B1F3A")
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#486581")
            textSize = 10f
        }
        val colHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#102A4C")
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D0D8E5")
            strokeWidth = 1f
        }

        val rowsPerPage = 28
        val pages = rows.ifEmpty { listOf(listOf("Tidak ada data")) }.chunked(rowsPerPage)
        val colWidth = (pageWidth - 64f) / headers.size.coerceAtLeast(1)

        pages.forEachIndexed { pageIndex, pageRows ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create())
            val c = page.canvas
            c.drawText(title, 32f, 44f, headerPaint)
            c.drawText("$subtitle • Halaman ${pageIndex + 1}/${pages.size}", 32f, 62f, subPaint)

            // Table header bar
            c.drawRect(32f, 78f, pageWidth - 32f, 100f, Paint().apply { color = Color.parseColor("#0B1F3A") })
            headers.forEachIndexed { idx, h ->
                c.drawText(h.take(18), 36f + idx * colWidth, 93f, colHeaderPaint)
            }

            var y = 118f
            pageRows.forEach { row ->
                row.forEachIndexed { idx, value ->
                    c.drawText(value.take(20), 36f + idx * colWidth, y, cellPaint)
                }
                c.drawLine(32f, y + 6f, pageWidth - 32f, y + 6f, linePaint)
                y += 23f
            }
            pdf.finishPage(page)
        }

        val file = File(context.cacheDir, fileName)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportPaymentReceiptPdf(
        context: Context,
        payment: PaymentEntity,
        event: EventEntity?
    ): File {
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 420, 1).create())
        val c = page.canvas
        val navy = Color.parseColor("#0B1F3A")
        val gold = Color.parseColor("#D4AF37")

        c.drawRect(0f, 0f, 595f, 84f, Paint().apply { color = navy })
        c.drawRect(0f, 84f, 595f, 90f, Paint().apply { color = gold })

        c.drawText("BUKTI PEMBAYARAN REUNI", 32f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold; textSize = 18f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        })
        c.drawText(event?.name ?: "Reunion Attend", 32f, 62f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 12f
        })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 11f }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 13f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val statusLabel = runCatching { PaymentStatus.valueOf(payment.status).label }.getOrDefault(payment.status)
        val methodLabel = runCatching { PaymentMethod.valueOf(payment.method).label }.getOrDefault(payment.method)

        val pairs = listOf(
            "No. Registrasi" to payment.registrationNumber,
            "Nama Peserta" to payment.participantName,
            "Kategori" to payment.categoryName,
            "Nominal" to Formatters.rupiah(payment.amount),
            "Metode" to methodLabel,
            "Status" to statusLabel,
            "Tanggal Transaksi" to Formatters.dateTime(payment.createdAt),
            "Verifikator" to (payment.verifiedByName ?: "-"),
            "Catatan" to payment.notes.ifBlank { "-" }
        )
        var y = 128f
        pairs.forEach { (k, v) ->
            c.drawText(k, 32f, y, labelPaint)
            c.drawText(v, 200f, y, valPaint)
            y += 28f
        }
        pdf.finishPage(page)

        val file = File(context.cacheDir, "Kwitansi_${payment.registrationNumber}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun openWhatsAppWithCard(
        context: Context,
        participant: ParticipantEntity,
        event: EventEntity?,
        cardPngFile: File? = null
    ) {
        val message = buildString {
            appendLine("Halo *${participant.fullName}*,")
            appendLine("Berikut Kartu Peserta Digital Anda untuk *${event?.name ?: "Reuni Alumni"}*:")
            appendLine("• No. Registrasi: ${participant.registrationNumber}")
            appendLine("• Angkatan: ${participant.batch}")
            appendLine("• Kategori: ${participant.categoryName}")
            appendLine("• Tanggal: ${event?.dateText ?: "-"} (${event?.timeText ?: "-"})")
            appendLine("• Lokasi: ${event?.location ?: "-"}")
            appendLine("Harap tunjukkan QR Code pada kartu saat registrasi kehadiran.")
        }

        if (cardPngFile != null) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cardPngFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Kirim Kartu Peserta via WhatsApp / Aplikasi"))
        } else {
            val phone = participant.whatsappNumber.filter { it.isDigit() }
            val url = "https://wa.me/$phone?text=${Uri.encode(message)}"
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun sendEmailIntent(context: Context, email: String, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "Kirim Email"))
    }
}
