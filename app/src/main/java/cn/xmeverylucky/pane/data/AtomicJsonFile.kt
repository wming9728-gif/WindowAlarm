package cn.xmeverylucky.pane.data

import java.io.File

/**
 * 原子写盘工具：先写入同目录临时文件再重命名覆盖目标文件，降低异常断电或进程被杀时的半写损坏风险。
 */
internal fun File.writeTextAtomically(text: String) {
    val tmp = File(parentFile, "$name.tmp")
    tmp.writeText(text)
    if (!tmp.renameTo(this)) {
        writeText(text)
        tmp.delete()
    }
}
