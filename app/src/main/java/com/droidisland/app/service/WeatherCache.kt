package com.droidisland.app.service

import android.content.Context
import android.util.AtomicFile
import com.droidisland.app.model.WeatherInfo
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/** Only the user's latest successful lookup is retained on this device. */
internal class WeatherCache(
    context: Context,
) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "weather_report_v1"))

    @Synchronized
    fun read(location: String): WeatherInfo? =
        try {
            DataInputStream(file.openRead()).use { input ->
                if (input.readUTF() != location) {
                    null
                } else {
                    WeatherInfo(
                        temperatureC = input.readInt(),
                        condition = input.readUTF(),
                        cityName = input.readUTF(),
                        observedAtMillis = input.readLong(),
                        cached = true,
                    )
                }
            }
        } catch (_: IOException) {
            null
        }

    @Synchronized
    fun save(
        location: String,
        report: WeatherInfo,
    ) {
        val temp = report.temperatureC ?: return
        val stream =
            try {
                file.startWrite()
            } catch (_: IOException) {
                return
            }
        try {
            DataOutputStream(stream).apply {
                writeUTF(location)
                writeInt(temp)
                writeUTF(report.condition)
                writeUTF(report.cityName)
                writeLong(report.observedAtMillis)
                flush()
            }
            file.finishWrite(stream)
        } catch (_: IOException) {
            file.failWrite(stream)
        }
    }
}
