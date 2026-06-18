package com.lexeler.zaryad.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lexeler.zaryad.util.RU
import com.lexeler.zaryad.util.monthTitle
import java.io.File
import java.time.YearMonth
import java.time.format.TextStyle

/**
 * Данные дня для PDF: doneSlots/expectedSlots — выполненные streak-слоты против ожидаемых,
 * studyMinutes — минуты учёбы за день.
 */
data class PdfDay(val doneSlots: Int, val expectedSlots: Int, val studyMinutes: Int)

object CalendarPdf {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 36f

    /** Строит PDF месяца и сохраняет в «Загрузки». Возвращает Uri или null. */
    fun exportMonth(context: Context, ym: YearMonth, days: Map<Int, PdfDay>): Uri? {
        return try {
            val doc = build(ym, days)
            val fileName = "zaryad_%04d_%02d.pdf".format(ym.year, ym.monthValue)
            try {
                saveToDownloads(context, doc, fileName)
            } finally {
                doc.close()
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun build(ym: YearMonth, days: Map<Int, PdfDay>): PdfDocument {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x18, 0x1C, 0x22); textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("Заряд · ${monthTitle(ym)}", MARGIN, MARGIN + 18f, title)

        val gridTop = MARGIN + 52f
        val gridLeft = MARGIN
        val gridRight = PAGE_W - MARGIN
        val cols = 7
        val cellW = (gridRight - gridLeft) / cols
        val headerH = 24f

        val dow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x6B, 0x72, 0x80); textSize = 11f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labels = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
        for (i in 0 until cols) {
            c.drawText(labels[i], gridLeft + cellW * i + cellW / 2f, gridTop + 14f, dow)
        }

        val first = ym.atDay(1)
        val startCol = (first.dayOfWeek.value + 6) % 7 // Пн = 0
        val daysInMonth = ym.lengthOfMonth()
        val rows = ((startCol + daysInMonth + 6) / 7)
        val gridBottom = PAGE_H - MARGIN - 90f
        val cellH = (gridBottom - (gridTop + headerH)) / rows

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.8f; color = Color.rgb(0xE2, 0xE5, 0xEA)
        }
        val dayNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x2A, 0x2F, 0x37); textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val minutes = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x55, 0x5B, 0x66); textSize = 9.5f; textAlign = Paint.Align.RIGHT
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        for (day in 1..daysInMonth) {
            val idx = startCol + (day - 1)
            val r = idx / 7
            val col = idx % 7
            val left = gridLeft + col * cellW
            val top = gridTop + headerH + r * cellH
            val rect = RectF(left + 1.5f, top + 1.5f, left + cellW - 1.5f, top + cellH - 1.5f)

            val info = days[day]
            fill.color = cellColor(fractionOf(info))
            c.drawRoundRect(rect, 6f, 6f, fill)
            c.drawRoundRect(rect, 6f, 6f, stroke)
            c.drawText(day.toString(), rect.left + 7f, rect.top + 16f, dayNum)
            val mins = info?.studyMinutes ?: 0
            if (mins > 0) c.drawText("${mins}м", rect.right - 7f, rect.bottom - 8f, minutes)
        }

        drawLegend(c, MARGIN, gridBottom + 28f, days, ym)

        doc.finishPage(page)
        return doc
    }

    /** Доля выполненных streak-слотов дня [0f..1f]. */
    private fun fractionOf(info: PdfDay?): Float {
        if (info == null || info.expectedSlots <= 0) return 0f
        return (info.doneSlots.toFloat() / info.expectedSlots).coerceIn(0f, 1f)
    }

    private fun cellColor(fraction: Float): Int = when {
        fraction >= 1f -> Color.rgb(0x7C, 0xB3, 0x42)
        fraction > 0f -> Color.rgb(0xC5, 0xE1, 0xA5)
        else -> Color.rgb(0xF2, 0xF3, 0xF5)
    }

    private fun drawLegend(c: Canvas, x: Float, y: Float, days: Map<Int, PdfDay>, ym: YearMonth) {
        val sw = Paint(Paint.ANTI_ALIAS_FLAG)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x55, 0x5B, 0x66); textSize = 10f }
        var cx = x
        listOf("нет" to 0f, "часть" to 0.5f, "готово" to 1f).forEach { (label, frac) ->
            sw.color = cellColor(frac)
            c.drawRoundRect(RectF(cx, y, cx + 18f, y + 13f), 3f, 3f, sw)
            c.drawText(label, cx + 23f, y + 11f, txt)
            cx += 78f
        }

        val fullDays = days.values.count { it.expectedSlots > 0 && it.doneSlots >= it.expectedSlots }
        val studyMin = days.values.sumOf { it.studyMinutes }
        val summary = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x2A, 0x2F, 0x37); textSize = 11f }
        c.drawText(
            "Дней закрыто: $fullDays  ·  Учёба: ${studyMin / 60} ч ${studyMin % 60} мин",
            x, y + 36f, summary,
        )
    }

    private fun saveToDownloads(context: Context, doc: PdfDocument, fileName: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
            try {
                resolver.openOutputStream(uri)?.use { out -> doc.writeTo(out) }
                    ?: throw java.io.IOException("openOutputStream вернул null")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        } else {
            // На API 26–28 пишем в свою папку (рантайм-разрешение не требуется).
            runCatching {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                file.outputStream().use { out -> doc.writeTo(out) }
                Uri.fromFile(file)
            }.getOrNull()
        }
    }
}
