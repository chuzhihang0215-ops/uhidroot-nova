package com.uhidroot.app.backend

import android.util.Log
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter

/**
 * 线程安全的日志落盘：单一 BufferedWriter + 锁（不再每行开关文件），
 * 同时镜像到 logcat 与界面；同一前缀的旧日志只保留最近 [KEEP_FILES] 份。
 */
class RunLogger private constructor(
    private val writer: BufferedWriter,
    private val tag: String,
    private val mirror: (String) -> Unit,
) : AutoCloseable {

    fun line(text: String) {
        synchronized(writer) {
            runCatching {
                writer.write(text)
                if (!text.endsWith("\n")) writer.write("\n")
                writer.flush()
            }
        }
        runCatching { Log.i(tag, text) }
        mirror(text)
    }

    override fun close() {
        synchronized(writer) { runCatching { writer.close() } }
    }

    companion object {
        /** Keep the directory bounded: one file per run/parse, drop the oldest. */
        private const val KEEP_FILES = 20

        fun open(
            directory: File,
            prefix: String,
            tag: String,
            mirror: (String) -> Unit = {},
        ): RunLogger {
            directory.mkdirs()
            prune(directory, prefix)
            val stamp = TimeStamps.fileStamp("yyyyMMdd-HHmmss-SSS")
            var file = File(directory, "$prefix-$stamp.log")
            var suffix = 1
            while (file.exists()) {
                file = File(directory, "$prefix-$stamp-" + suffix++ + ".log")
            }
            return RunLogger(BufferedWriter(FileWriter(file, true)), tag, mirror)
        }

        private fun prune(directory: File, prefix: String) {
            val stale = directory.listFiles { file ->
                file.isFile && file.name.startsWith("$prefix-") && file.name.endsWith(".log")
            }?.sortedByDescending { it.lastModified() }.orEmpty()
            stale.drop(KEEP_FILES).forEach { runCatching { it.delete() } }
        }
    }
}
