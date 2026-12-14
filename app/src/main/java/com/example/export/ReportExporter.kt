package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.domain.FamilyProfile
import com.example.domain.HistoryRecord
import com.example.domain.LocalDay
import com.example.domain.TimeOfDay
import java.io.BufferedWriter
import java.io.OutputStreamWriter

object ReportExporter {

    fun writeCsv(
        context: Context,
        uri: Uri,
        records: List<HistoryRecord>,
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            BufferedWriter(OutputStreamWriter(out, Charsets.UTF_8)).use { writer ->
                writer.write("Date,Time,Medicine,Dose,Status\n")
                for (r in records) {
                    val safeMed = r.medicineName.replace("\"", "\"\"")
                    val safeDose = r.dose.replace("\"", "\"\"")
                    val formattedTime = TimeOfDay.fromHhMm(r.scheduledTime).format12h()
                    writer.write("${r.date.formatIso()},$formattedTime,\"$safeMed\",\"$safeDose\",${r.status.label}\n")
                }
            }
        } ?: error("Could not open output stream")
    }

    fun writePdf(
        context: Context,
        uri: Uri,
        profile: FamilyProfile,
        records: List<HistoryRecord>,
        generatedOn: LocalDay = LocalDay.today(),
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 width in points
        val pageHeight = 842 // A4 height in points
        val margin = 40f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#12302B")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#1F8A64")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#12302B")
            textSize = 11f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#52695F")
            textSize = 10f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#DCE8E1")
            strokeWidth = 1f
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#EEF6F1")
        }

        val takenCount = records.count { it.status.name == "TAKEN" }
        val missedCount = records.count { it.status.name == "MISSED" }
        val skippedCount = records.count { it.status.name == "SKIPPED" }
        val adherence = if (records.isNotEmpty()) (takenCount * 100) / records.size else 0

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin + 12f

        // Header
        canvas.drawText("DOSEKEEPER · MEDICATION HISTORY REPORT", margin, y, subtitlePaint)
        y += 22f
        canvas.drawText(profile.fullName, margin, y, titlePaint)
        y += 16f
        canvas.drawText(
            "${profile.displayRelation} · ${profile.age} years old · Generated ${generatedOn.formatDisplay()}",
            margin,
            y,
            mutedPaint,
        )
        y += 16f
        canvas.drawRect(margin, y, pageWidth - margin, y + 46f, headerBgPaint)
        canvas.drawText(
            "7-Day Summary:   Adherence $adherence%   |   Taken: $takenCount   |   Skipped: $skippedCount   |   Missed: $missedCount",
            margin + 12f,
            y + 27f,
            bodyPaint,
        )
        y += 66f

        fun drawTableHeader() {
            canvas.drawText("DATE", margin, y, subtitlePaint)
            canvas.drawText("TIME", margin + 95f, y, subtitlePaint)
            canvas.drawText("MEDICINE", margin + 170f, y, subtitlePaint)
            canvas.drawText("DOSE", margin + 335f, y, subtitlePaint)
            canvas.drawText("STATUS", margin + 445f, y, subtitlePaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f
        }

        drawTableHeader()

        if (records.isEmpty()) {
            canvas.drawText("No medication history recorded in the past 7 days.", margin, y, mutedPaint)
        } else {
            for (record in records) {
                if (y > pageHeight - 60f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 16f
                    drawTableHeader()
                }
                canvas.drawText(record.date.formatDisplay(), margin, y, bodyPaint)
                canvas.drawText(TimeOfDay.fromHhMm(record.scheduledTime).format12h(), margin + 95f, y, bodyPaint)
                canvas.drawText(record.medicineName.take(24), margin + 170f, y, bodyPaint)
                canvas.drawText(record.dose.take(16), margin + 335f, y, bodyPaint)
                canvas.drawText(record.status.label, margin + 445f, y, bodyPaint)
                y += 18f
                canvas.drawLine(margin, y - 6f, pageWidth - margin, y - 6f, linePaint)
            }
        }

        doc.finishPage(page)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            doc.writeTo(out)
        } ?: error("Could not open PDF output stream")
        doc.close()
    }
}
