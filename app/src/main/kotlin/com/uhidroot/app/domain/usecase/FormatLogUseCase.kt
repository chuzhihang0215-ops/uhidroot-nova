package com.uhidroot.app.domain.usecase

import com.uhidroot.app.domain.model.LogEntry
import com.uhidroot.app.domain.model.LogTone

class FormatLogUseCase {
    operator fun invoke(line: String): LogEntry {
        val text = stripAnsi(if (line.endsWith('\n')) line else "$line\n")
        val mark = leadingMark.find(text)?.groupValues?.get(1)
        val tagged = leadingMark.replaceFirst(text, "")
        val body = tagged.replaceFirst(sourceTag, "")
        val marker = body.getOrNull(1).takeIf { body.startsWith('[') && body.getOrNull(2) == ']' }
        val message = body.replace(leadingTags, "").removePrefix("=== ")
        val tone = when (mark) {
            "->" -> LogTone.Error
            "b" -> if (tagged.contains("connected") && !tagged.contains("disconnected")) {
                LogTone.Success
            } else {
                LogTone.Progress
            }

            "s" -> if (looksLikeError(tagged)) LogTone.Error else LogTone.Shizuku
            "k" -> if (tagged.startsWith("result:")) resultTone(tagged) else LogTone.Kotlin
            /* 本项目解析管线新增的标记：<i> 信息 / <w> 警告 / <e> 错误。 */
            "i" -> if (looksLikeError(tagged)) LogTone.Error else LogTone.Progress
            "w" -> LogTone.Warning
            "e" -> LogTone.Error
            null -> when {
                tagged.startsWith("result:") -> resultTone(tagged)
                isWriteRound(message) -> if (marker == '-' || marker == '!') LogTone.Error else LogTone.Progress
                marker == '+' -> LogTone.Success
                /* tool 的自动重试类提示（槽位被别人抢走、oracle 未命中后退到确定性回收）
                 * 不是失败：链路会自愈继续。用黄色警告而不是红色错误。 */
                marker == '-' || marker == '!' -> if (isRetryNote(message)) LogTone.Warning else LogTone.Error
                marker == '*' -> LogTone.Warning
                body.startsWith("error", ignoreCase = true) -> LogTone.Error
                body.startsWith("warning", ignoreCase = true) -> LogTone.Warning
                else -> LogTone.Default
            }

            else -> LogTone.Default
        }
        return LogEntry(tagged, tone)
    }

    /* 只把明确的"自我修复重试"降级为 Warning：tool 实际输出是
     * 「[-] slot reuse mismatch … retry」与「[!] oracle capture failed; deterministic reclaim」，
     * 之前只匹配 "retry" 会把任何含该词的真实错误也降级。 */
    private fun isRetryNote(message: String): Boolean =
        message.contains("slot reuse mismatch") ||
            message.contains("deterministic reclaim") ||
            message.contains("retrying")

    private fun isWriteRound(message: String): Boolean = listOf("W1", "W2", "W3", "Write 1").any(message::startsWith)

    private fun resultTone(text: String): LogTone =
        if (listOf("failed", "unsupported", "cancelled").any(text::contains)) LogTone.Error else LogTone.Success

    private fun looksLikeError(text: String): Boolean {
        val lower = text.lowercase()
        return lower.startsWith("error") ||
                listOf("fail", "cannot", "unable", "denied", "refus").any(lower::contains)
    }

    private fun stripAnsi(value: String): String = value.replace(ansi, "")

    private companion object {
        val ansi = Regex("\\u001B\\[[;\\d]*m")
        val leadingMark = Regex("^<(b|s|k|i|w|e|->)>\\s*")
        val sourceTag = Regex("^\\[[a-z]+]\\s+")
        val leadingTags = Regex("^(\\[[^]]+]|<[^>]+>)\\s*")
    }
}
