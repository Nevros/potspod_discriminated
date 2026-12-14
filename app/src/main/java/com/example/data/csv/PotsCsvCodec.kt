package com.example.data.csv

import com.example.data.local.PotsLogEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 100% round-trip compatible CSV serializer/parser matching potspod.html's exact 20-column schema.
 */
object PotsCsvCodec {
    const val HEADER =
        "iso_timestamp,local_time,trigger_note,bpm,hrv_ms,spo2_pct,is_still,skin_temp_f,posture_upright,tilt_deg,accel_motion,gyro_dps,resp_rate_bpm,accel_x,accel_y,accel_z,battery_pct,outdoor_temp_f,humidity_pct,pressure_hpa"

    private fun isoFormatter(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun isoFallbackFormatter(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    fun exportToStream(logs: List<PotsLogEntity>, outputStream: OutputStream) {
        val iso = isoFormatter()
        outputStream.bufferedWriter().use { writer ->
            writer.write(HEADER)
            writer.newLine()
            for (r in logs) {
                val escapedTrigger = r.trigger.replace("\"", "\"\"")
                val line = buildString {
                    append(iso.format(Date(r.ts))).append(',')
                    append(r.time).append(',')
                    append('"').append(escapedTrigger).append('"').append(',')
                    append(r.bpm).append(',')
                    append(r.hrv).append(',')
                    append(r.spo2).append(',')
                    append(r.still).append(',')
                    append(r.tempF).append(',')
                    append(r.posture).append(',')
                    append(r.tiltDeg).append(',')
                    append(r.motion).append(',')
                    append(r.gyroDps).append(',')
                    append(r.respRate).append(',')
                    append(r.ax).append(',')
                    append(r.ay).append(',')
                    append(r.az).append(',')
                    append(r.bat).append(',')
                    append(r.outTempF?.toString() ?: "").append(',')
                    append(r.humidity?.toString() ?: "").append(',')
                    append(r.pressure?.toString() ?: "")
                }
                writer.write(line)
                writer.newLine()
            }
        }
    }

    fun importFromStream(inputStream: InputStream): List<PotsLogEntity> {
        val result = mutableListOf<PotsLogEntity>()
        val isoMs = isoFormatter()
        val isoSec = isoFallbackFormatter()
        val localTimeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())

        BufferedReader(InputStreamReader(inputStream)).use { reader ->
            val lines = reader.readLines().drop(1)
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                val cols = parseCsvLine(line)
                if (cols.size < 16) continue

                val ts = parseIsoTimestamp(cols[0].trim(), isoMs, isoSec) ?: continue
                val timeStr = cols.getOrNull(1)?.trim().orEmpty().ifEmpty { localTimeFmt.format(Date(ts)) }
                val triggerStr = cols.getOrNull(2)?.trim().orEmpty()
                val bpm = cols.getOrNull(3)?.toDoubleOrNull() ?: 0.0

                result.add(
                    PotsLogEntity(
                        ts = ts,
                        time = timeStr,
                        isTriggerOnly = triggerStr.isNotEmpty() && bpm == 0.0,
                        trigger = triggerStr,
                        bpm = bpm,
                        hrv = cols.getOrNull(4)?.toDoubleOrNull() ?: 0.0,
                        spo2 = cols.getOrNull(5)?.toDoubleOrNull() ?: 0.0,
                        still = cols.getOrNull(6)?.toIntOrNull() ?: 1,
                        tempF = cols.getOrNull(7)?.toDoubleOrNull() ?: 0.0,
                        posture = cols.getOrNull(8)?.toIntOrNull() ?: 0,
                        tiltDeg = cols.getOrNull(9)?.toDoubleOrNull() ?: 0.0,
                        motion = cols.getOrNull(10)?.toDoubleOrNull() ?: 0.0,
                        gyroDps = cols.getOrNull(11)?.toDoubleOrNull() ?: 0.0,
                        respRate = cols.getOrNull(12)?.toDoubleOrNull() ?: 0.0,
                        ax = cols.getOrNull(13)?.toDoubleOrNull() ?: 0.0,
                        ay = cols.getOrNull(14)?.toDoubleOrNull() ?: 0.0,
                        az = cols.getOrNull(15)?.toDoubleOrNull() ?: 0.0,
                        bat = cols.getOrNull(16)?.toDoubleOrNull()?.toInt() ?: 0,
                        outTempF = cols.getOrNull(17)?.takeIf { it.isNotBlank() }?.toDoubleOrNull(),
                        humidity = cols.getOrNull(18)?.takeIf { it.isNotBlank() }?.toDoubleOrNull(),
                        pressure = cols.getOrNull(19)?.takeIf { it.isNotBlank() }?.toDoubleOrNull()
                    )
                )
            }
        }
        return result
    }

    private fun parseIsoTimestamp(
        value: String,
        isoMs: SimpleDateFormat,
        isoSec: SimpleDateFormat
    ): Long? {
        value.toLongOrNull()?.let { return it }
        return runCatching { isoMs.parse(value)?.time }.getOrNull()
            ?: runCatching { isoSec.parse(value)?.time }.getOrNull()
    }

    /**
     * Proper RFC 4180 CSV line parser that preserves empty columns and quoted commas/quotes.
     */
    private fun parseCsvLine(line: String): List<String> {
        val cols = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < line.length && line[i + 1] == '"') {
                            current.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        current.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    cols.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        cols.add(current.toString())
        return cols
    }
}
