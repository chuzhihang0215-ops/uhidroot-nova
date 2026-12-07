package com.uhidroot.app.backend

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * late-load.sh 的静态护栏。
 *
 * 背景：这个脚本里的 `$$ /$? / $@` 必须原样出现在产物里；历史上两次被
 * "String.replace 的 $$ 语义" 或模板插值吃掉（`_p=$`、`_self_start … /proc/$/stat`），
 * 而 `bash -n` 抓不到这类"语法合法但语义错误"的拼写。这里用最小集合在 CI 阶段兜住。
 */
class LateLoadScriptTest {

    private fun script(): File {
        val candidates = listOf(
            File("src/main/assets/late-load.sh"),
            File("app/src/main/assets/late-load.sh"),
        )
        return candidates.firstOrNull { it.isFile } ?: error("找不到 late-load.sh，工作目录=" + File(".").absolutePath)
    }

    @Test
    fun `pid expansions are not swallowed`() {
        val text = script().readText()
        assertTrue("缺少 _p=$$（祖先 PID 基线）", text.contains("_p=$$"))
        assertTrue("缺少 /proc/$$/stat（本次运行 starttime 基线）", text.contains("/proc/$$/stat"))
        assertFalse("出现了被吞成单 $ 的 /proc/$/stat", text.contains("/proc/$/stat"))
    }

    @Test
    fun `holder kill only targets this run`() {
        val text = script().readText()
        assertTrue("缺少 starttime 比较", text.contains("_q_start") && text.contains("-lt \"\$_self_start\""))
        assertTrue("缺少 self_start 日志（排障需要）", text.contains("self_start="))
    }
    @Test
    fun `guard unload happens before any other work`() {
        /* 已上锁设备上，从提权到 rmmod 之间的窗口会被 root_check 抓到并发 kevent；
         * 卸载越早越好，所以它必须排在第一条 === 日志之前。 */
        val text = script().readText()
        val guardAt = text.indexOf("guard unloaded")
        val bannerAt = text.indexOf("\"=== \$(date) ===\"")
        assertTrue("缺少 guard 卸载", guardAt > 0)
        assertTrue("缺少 === 横幅日志", bannerAt > 0)
        assertTrue("guard 卸载应排在横幅日志之前", guardAt < bannerAt)
        assertTrue("rmmod 失败必须写明后果", text.contains("guard 卸载失败"))
    }

}
