package cn.xmeverylucky.pane.data

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import cn.xmeverylucky.pane.R
import java.io.File
import java.util.concurrent.Executors

object RingtoneFiles {

    private const val DIR = "ringtones"
    private const val MAX_BYTES = 30L * 1024 * 1024
    private val fileLock = Any()
    private val pruneExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "Pane-RingtonePrune").apply { isDaemon = true }
    }

    private fun dir(context: Context) =
        File(context.createDeviceProtectedStorageContext().filesDir, DIR).apply { mkdirs() }

    fun import(context: Context, source: Uri): Result<Uri> = runCatching {
        val (name, size) = queryNameAndSize(context, source)
        val tooLargeMsg = context.getString(R.string.ringtone_too_large)
        require(size == null || size <= MAX_BYTES) { tooLargeMsg }
        synchronized(fileLock) {
            val target = File(dir(context), "${System.currentTimeMillis()}_${name.replace(Regex("[\\\\/:*?\"<>|]"), "_")}")
            val input = context.contentResolver.openInputStream(source)
                ?: error(context.getString(R.string.ringtone_unreadable))
            input.use { inp -> target.outputStream().use { inp.copyTo(it) } }
            val problem = when {
                target.length() > MAX_BYTES -> tooLargeMsg
                !isPlayable(target) -> context.getString(R.string.ringtone_unplayable)
                else -> null
            }
            if (problem != null) {
                target.delete()
                error(problem)
            }
            Uri.fromFile(target)
        }
    }

    fun displayName(context: Context, uri: String): String? {
        val path = Uri.parse(uri).takeIf { it.scheme == "file" }?.path ?: return null
        val file = File(path)
        if (file.parentFile != dir(context)) return null
        return file.name.substringAfter('_').substringBeforeLast('.')
    }

    fun prune(context: Context, used: Collection<String?>) {
        synchronized(fileLock) {
            val keep = used.mapNotNull { uri -> uri?.let { Uri.parse(it).path } }.toSet()
            dir(context).listFiles()?.filter { it.path !in keep }?.forEach { it.delete() }
        }
    }

    fun pruneAsync(context: Context, usedProvider: () -> Collection<String?>) {
        val appContext = context.applicationContext
        pruneExecutor.execute {
            runCatching {
                synchronized(fileLock) {
                    val keep = usedProvider().mapNotNull { uri -> uri?.let { Uri.parse(it).path } }.toSet()
                    dir(appContext).listFiles()?.filter { it.path !in keep }?.forEach { it.delete() }
                }
            }
        }
    }

    private fun queryNameAndSize(context: Context, uri: Uri): Pair<String, Long?> {
        val defaultName = context.getString(R.string.ringtone_default_name)
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)?.takeIf { it.isNotBlank() } ?: defaultName
                    val size = if (c.isNull(1)) null else c.getLong(1)
                    return name to size
                }
            }
        return defaultName to null
    }

    private fun isPlayable(file: File): Boolean {
        val mp = MediaPlayer()
        return try {
            mp.setDataSource(file.path)
            mp.prepare()
            true
        } catch (e: Exception) {
            false
        } finally {
            mp.release()
        }
    }
}
