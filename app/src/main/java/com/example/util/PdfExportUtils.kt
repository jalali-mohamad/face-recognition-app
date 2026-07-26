package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.domain.model.AttendanceWithEmployee
import java.io.File
import java.io.FileOutputStream

object PdfExportUtils {

    fun exportAttendanceToPdf(
        context: Context,
        list: List<AttendanceWithEmployee>,
        title: String,
        fileName: String
    ): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Size
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 14f
            isAntiAlias = true
        }

        val titlePaint = Paint().apply {
            color = Color.rgb(24, 84, 150)
            textSize = 20f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val headerPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 12f
            isFakeBoldText = true
            isAntiAlias = true
        }

        var y = 50f

        // Title
        canvas.drawText("گزارش حضور و غیاب - $title", 50f, y, titlePaint)
        y += 40f

        // Column Headers
        canvas.drawText("نام کارمند", 50f, y, headerPaint)
        canvas.drawText("تاریخ", 200f, y, headerPaint)
        canvas.drawText("ورود", 300f, y, headerPaint)
        canvas.drawText("خروج", 380f, y, headerPaint)
        canvas.drawText("مدت", 460f, y, headerPaint)
        y += 20f

        canvas.drawLine(50f, y, 545f, y, headerPaint)
        y += 25f

        // Rows
        for (item in list.take(25)) { // Max rows per page for clean layout
            val emp = item.employee
            val att = item.attendance
            val shamsiDate = if (att.checkInTime > 0) PersianUtils.getPersianDateString(att.checkInTime) else att.date
            val checkInStr = PersianUtils.formatTime(att.checkInTime)
            val checkOutStr = att.checkOutTime?.let { PersianUtils.formatTime(it) } ?: "-"
            val durationStr = PersianUtils.formatDuration(att.totalDurationMinutes)

            canvas.drawText("${emp.firstName} ${emp.lastName}", 50f, y, paint)
            canvas.drawText(shamsiDate, 200f, y, paint)
            canvas.drawText(checkInStr, 300f, y, paint)
            canvas.drawText(checkOutStr, 380f, y, paint)
            canvas.drawText(durationStr, 460f, y, paint)

            y += 25f
            if (y > 780f) break
        }

        pdfDocument.finishPage(page)

        val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            ?: context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir

        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }

        val outputFile = File(downloadsDir, "$fileName.pdf")
        FileOutputStream(outputFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return outputFile
    }
}
