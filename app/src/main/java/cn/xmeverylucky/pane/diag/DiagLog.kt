package cn.xmeverylucky.pane.diag

import android.app.AlarmManager
import androidx.core.util.AtomicFile
import cn.xmeverylucky.pane.BuildConfig
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object DiagLog {

    private const val FILE_NAME = "diag.log"
    private const val MAX_BYTES = 64 * 1024
    private val TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS xxx")
    private var logFile: File? = null

    fun init(dir: File) {
        if (!BuildConfig.DEBUG) return
        logFile = File(dir, FILE_NAME)
    }

    fun purge(dir: File) {
        logFile = null
        val target = File(dir, FILE_NAME)
        AtomicFile(target).delete()
    }

    @Synchronized
    fun log(message: String) {
        if (!BuildConfig.DEBUG) return
        val target = logFile ?: return
        val entry = "${time(Instant.now())}  $message\n"
        try {
            val current = readExisting(target)
            val combined = if (current.length + entry.length > MAX_BYTES) {
                val trimmed = current.substring(current.length / 2).substringAfter('\n')
                trimmed + entry
            } else {
                current + entry
            }
            writeAtomically(target, combined)
        } catch (_: IOException) {
        }
    }

    fun error(message: String, t: Throwable) {
        if (!BuildConfig.DEBUG) return
        val trace = t.stackTraceToString().lineSequence().take(12).joinToString("\n    ")
        log("$message\n    $trace")
    }

    @Synchronized
    fun read(): String {
        if (!BuildConfig.DEBUG) return ""
        val target = logFile ?: return ""
        return try {
            readExisting(target)
        } catch (_: IOException) {
            ""
        }
    }

    @Synchronized
    fun clear() {
        val target = logFile ?: return
        AtomicFile(target).delete()
    }

    fun time(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        instant.atZone(zone).format(TIME)

    fun nextAlarmClock(alarmManager: AlarmManager): String {
        if (!BuildConfig.DEBUG) return ""
        val next = alarmManager.nextAlarmClock ?: return "No scheduled alarm clock in system"
        val owner = next.showIntent?.creatorPackage ?: "unknown"
        return "System next alarm clock ${time(Instant.ofEpochMilli(next.triggerTime))}, owner=$owner"
    }

    private fun readExisting(target: File): String {
        val atomic = AtomicFile(target)
        if (!target.exists()) return ""
        return atomic.readFully().toString(Charsets.UTF_8)
    }

    private fun writeAtomically(target: File, content: String) {
        val atomic = AtomicFile(target)
        val out = atomic.startWrite()
        try {
            out.write(content.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(out)
        } catch (e: IOException) {
            atomic.failWrite(out)
            throw e
        }
    }
}
