package com.uhidroot.app.backend

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 文件名/日志用的时间戳。
 *
 * 之前 5 处各自 `SimpleDateFormat(pattern, locale)`：格式串散落、Locale 一处用默认一处用 US，
 * 导致同一台设备上文件名的排序与日志时间可能不一致。
 */
object TimeStamps {

    /** 文件名用（UTC 无关的本地时间，固定 Locale.US 避免阿拉伯数字/月份本地化）。 */
    fun fileStamp(pattern: String = "yyyyMMdd-HHmmss"): String =
        SimpleDateFormat(pattern, Locale.US).format(Date())

    /** 界面展示用（跟随系统语言）。 */
    fun displayStamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}
