package cn.xmeverylucky.pane.data

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import cn.xmeverylucky.pane.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

object RingtoneFiles {

    private const val DIR = "ringtones"
    private const val MAX_BYTES = 30L * 1024 * 1024
    private val fileLock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun dir(context: Context): File =
        File(context.createDeviceProtectedStorageContext().filesDir, DIR).apply { mkdirs() }

    fun import(context: Context, source: Uri): Result<Uri> {
        return try {
            val (name, size) = queryNameAndSize(context, source)
            val tooLargeMsg = context.getString(R.string.ringtone_too_large)
            if (size != null && size > MAX_BYTES) {
                return Result.failure(IllegalArgumentException(tooLargeMsg))
            }
            synchronized(fileLock) {
                val sanitizedName = name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val target = File(dir(context), "${System.currentTimeMillis()}_$sanitizedName")
                val input = context.contentResolver.openInputStream(source)
                    ?: return Result.failure(IOException(context.getString(R.string.ringtone_unreadable)))
                input.use { inp -> target.outputStream().use { inp.copyTo(it) } }
                val problem = when {
                    target.length() > MAX_BYTES -> tooLargeMsg
                    !isPlayable(target) -> context.getString(R.string.ringtone_unplayable)
                    else -> null
                }
                if (problem != null) {
                    target.delete()
                    return Result.failure(IllegalArgumentException(problem))
                }
                Result.success(Uri.fromFile(target))
            }
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: SecurityException) {
            Result.failure(e)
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
        ioScope.launch {
            prune(appContext, usedProvider())
        }
    }

    private fun queryNameAndSize(context: Context, uri: Uri): Pair<String, Long?> {
        val defaultName = context.getString(R.string.ringtone_default_name)
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: defaultName
                    val size = if (cursor.isNull(1)) null else cursor.getLong(1)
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
        } catch (_: Exception) {
            false
        } finally {
            mp.release()
        }
    }
}
