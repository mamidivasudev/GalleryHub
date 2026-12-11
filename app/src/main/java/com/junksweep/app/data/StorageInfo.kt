package com.junksweep.app.data

import android.os.Environment
import android.os.StatFs

object StorageInfo {
    data class Info(val total: Long, val free: Long)

    fun read(): Info = try {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        Info(stat.totalBytes, stat.availableBytes)
    } catch (e: Exception) {
        Info(0, 0)
    }
}
