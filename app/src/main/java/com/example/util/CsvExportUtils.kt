package com.example.util

import android.content.Context
import android.os.Environment
import com.example.domain.model.AttendanceWithEmployee
import java.io.File

object CsvExportUtils {

    fun exportAttendanceToCsv(context: Context, list: List<AttendanceWithEmployee>, fileName: String): File {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            ?: context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir

        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }

        val file = File(downloadsDir, "$fileName.csv")
        file.bufferedWriter(Charsets.UTF_8).use { writer ->
            // Write UTF-8 BOM for Excel Persian compatibility
            writer.write("\uFEFF")
            writer.write("شناسه,نام,نام خانوادگی,تاریخ,ساعت ورود,ساعت خروج,مدت زمان (دقیقه),وضعیت,ویرایش دستی\n")

            for (item in list) {
                val att = item.attendance
                val emp = item.employee
                val shamsiDate = if (att.checkInTime > 0) PersianUtils.getPersianDateString(att.checkInTime) else att.date
                val checkInStr = PersianUtils.formatTime(att.checkInTime)
                val checkOutStr = att.checkOutTime?.let { PersianUtils.formatTime(it) } ?: "-"
                val durationStr = att.totalDurationMinutes?.toString() ?: "-"
                val isEdited = if (att.manuallyEdited) "بله" else "خیر"

                writer.write("${emp.id},\"${emp.firstName}\",\"${emp.lastName}\",\"$shamsiDate\",\"$checkInStr\",\"$checkOutStr\",\"$durationStr\",\"${att.status}\",\"$isEdited\"\n")
            }
        }
        return file
    }
}
