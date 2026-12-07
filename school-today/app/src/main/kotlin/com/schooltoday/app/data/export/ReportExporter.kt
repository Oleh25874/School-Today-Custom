package com.schooltoday.app.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ExportFormat { PNG, PDF }

data class ExportRow(
    val subject: String,
    val value: String,
    val secondary: String = "",
)

/**
 * Генератор охайних звітів успішності та табелів у форматах PNG та PDF
 * (нативно через Canvas і PdfDocument без сторонніх бібліотек).
 */
object ReportExporter {

    private val DateFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("uk"))

    fun exportAndShare(
        context: Context,
        format: ExportFormat,
        title: String,
        subtitle: String,
        summaryLabel: String,
        rows: List<ExportRow>,
    ) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val (file, mime) = when (format) {
            ExportFormat.PNG -> {
                val out = File(dir, "school_today_$stamp.png")
                renderPng(out, title, subtitle, summaryLabel, rows)
                out to "image/png"
            }
            ExportFormat.PDF -> {
                val out = File(dir, "school_today_$stamp.pdf")
                renderPdf(out, title, subtitle, summaryLabel, rows)
                out to "application/pdf"
            }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun renderPng(
        file: File,
        title: String,
        subtitle: String,
        summaryLabel: String,
        rows: List<ExportRow>,
    ) {
        val width = 1080
        val padding = 64f
        val rowHeight = 76f
        val headerHeight = 250f
        val footerHeight = 96f
        val contentHeight = (rows.size.coerceAtLeast(1) * rowHeight)
        val totalHeight = (headerHeight + contentHeight + footerHeight).toInt()

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawReportPage(canvas, width.toFloat(), totalHeight.toFloat(), padding, headerHeight, rowHeight, title, subtitle, summaryLabel, rows)
        FileOutputStream(file).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
    }

    private fun renderPdf(
        file: File,
        title: String,
        subtitle: String,
        summaryLabel: String,
        rows: List<ExportRow>,
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val padding = 36f
        val headerHeight = 148f
        val rowHeight = 40f
        val maxRowsFirst = ((pageHeight - headerHeight - 60f) / rowHeight).toInt().coerceAtLeast(1)
        val maxRowsNext = ((pageHeight - 80f) / rowHeight).toInt().coerceAtLeast(1)

        var offset = 0
        var pageNum = 1
        while (offset < rows.size || (rows.isEmpty() && pageNum == 1)) {
            val count = if (pageNum == 1) maxRowsFirst else maxRowsNext
            val chunk = if (rows.isEmpty()) emptyList() else rows.subList(offset, (offset + count).coerceAtMost(rows.size))
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = doc.startPage(pageInfo)
            if (pageNum == 1) {
                drawReportPage(
                    page.canvas,
                    pageWidth.toFloat(),
                    pageHeight.toFloat(),
                    padding,
                    headerHeight,
                    rowHeight,
                    title,
                    subtitle,
                    summaryLabel,
                    chunk,
                    scale = 0.56f,
                )
            } else {
                drawContinuationPage(
                    page.canvas,
                    pageWidth.toFloat(),
                    pageHeight.toFloat(),
                    padding,
                    rowHeight,
                    chunk,
                    scale = 0.56f,
                )
            }
            doc.finishPage(page)
            offset += chunk.size
            pageNum++
            if (rows.isEmpty()) break
        }

        FileOutputStream(file).use { fos -> doc.writeTo(fos) }
        doc.close()
    }

    private fun drawReportPage(
        canvas: Canvas,
        width: Float,
        height: Float,
        padding: Float,
        headerHeight: Float,
        rowHeight: Float,
        title: String,
        subtitle: String,
        summaryLabel: String,
        rows: List<ExportRow>,
        scale: Float = 1f,
    ) {
        canvas.drawColor(Color.parseColor("#F8FAFC"))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 44f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 28f * scale
        }
        val summaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 30f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val topY = padding + 44f * scale
        canvas.drawText(title, padding, topY, titlePaint)
        if (subtitle.isNotBlank()) {
            canvas.drawText(subtitle, padding, topY + 42f * scale, subPaint)
        }
        if (summaryLabel.isNotBlank()) {
            canvas.drawText(summaryLabel, padding, topY + 86f * scale, summaryPaint)
        }

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 2f * scale
        }
        canvas.drawLine(padding, headerHeight - 16f * scale, width - padding, headerHeight - 16f * scale, dividerPaint)

        drawRows(canvas, width, padding, headerHeight, rowHeight, rows, scale)

        val dateStr = LocalDate.now().format(DateFormat)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f * scale
        }
        canvas.drawText("School Today · $dateStr", padding, height - padding * 0.6f, footerPaint)
    }

    private fun drawContinuationPage(
        canvas: Canvas,
        width: Float,
        height: Float,
        padding: Float,
        rowHeight: Float,
        rows: List<ExportRow>,
        scale: Float,
    ) {
        canvas.drawColor(Color.parseColor("#F8FAFC"))
        drawRows(canvas, width, padding, padding, rowHeight, rows, scale)
        val dateStr = LocalDate.now().format(DateFormat)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f * scale
        }
        canvas.drawText("School Today · $dateStr", padding, height - padding * 0.6f, footerPaint)
    }

    private fun drawRows(
        canvas: Canvas,
        width: Float,
        padding: Float,
        startY: Float,
        rowHeight: Float,
        rows: List<ExportRow>,
        scale: Float,
    ) {
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEF2F6")
        }
        val subjectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 28f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f * scale
        }
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFBF1")
        }
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 28f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val maxSubjectWidth = width - padding * 2 - 140f * scale
        rows.forEachIndexed { idx, row ->
            val y = startY + idx * rowHeight
            if (idx % 2 == 0) {
                canvas.drawRoundRect(
                    RectF(padding, y, width - padding, y + rowHeight - 6f * scale),
                    12f * scale,
                    12f * scale,
                    zebraPaint,
                )
            }
            val textY = if (row.secondary.isNotBlank()) y + rowHeight * 0.44f else y + rowHeight * 0.60f
            val clippedSubject = ellipsize(row.subject, subjectPaint, maxSubjectWidth)
            canvas.drawText(clippedSubject, padding + 16f * scale, textY, subjectPaint)
            if (row.secondary.isNotBlank()) {
                canvas.drawText(
                    ellipsize(row.secondary, secPaint, maxSubjectWidth),
                    padding + 16f * scale,
                    y + rowHeight * 0.78f,
                    secPaint,
                )
            }

            val badgeW = 96f * scale
            val badgeH = 44f * scale
            val badgeLeft = width - padding - badgeW - 12f * scale
            val badgeTop = y + (rowHeight - 6f * scale - badgeH) / 2f
            canvas.drawRoundRect(
                RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH),
                10f * scale,
                10f * scale,
                badgeBg,
            )
            canvas.drawText(
                row.value.ifBlank { "—" },
                badgeLeft + badgeW / 2f,
                badgeTop + badgeH * 0.68f,
                badgeText,
            )
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
