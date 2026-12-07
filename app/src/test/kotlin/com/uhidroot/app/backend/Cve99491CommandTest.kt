package com.uhidroot.app.backend

import com.uhidroot.app.domain.model.ToolSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Cve99491CommandTest {

    private fun command(settings: ToolSettings) =
        Cve99491Command.build("/data/local/tmp/stage", settings)

    @Test
    fun `safe mode skips manager handover su wait and soft reboot`() {
        val cmd = command(ToolSettings(safeMode = true, softReboot = true))
        assertTrue(cmd.contains("CVE99491_SHELL_CMD='id; getenforce'"))
        assertFalse(cmd.contains("monkey -p"))
        assertFalse(cmd.contains("su -c"))
        assertFalse(cmd.contains("soft-reboot requested="))
        assertTrue(cmd.contains("safe mode: manager handover skipped"))
    }

    @Test
    fun `normal mode launches selected manager and requests soft reboot`() {
        val cmd = command(
            ToolSettings(
                softReboot = true,
                managerPackage = "com.sukisu.ultra",
            ),
        )
        assertTrue(cmd.contains("MGR_PKG='com.sukisu.ultra'"))
        assertTrue(cmd.contains("monkey -p 'com.sukisu.ultra'"))
        /* 软重启路径改为动态解析 ksud，并保留 zygote 回退与失败告警（rc=126 不再被当成功） */
        assertTrue(cmd.contains("soft-reboot"))
        assertTrue(cmd.contains("ctl.restart zygote"))
        assertTrue(cmd.contains("ksud soft-reboot failed"))
        assertTrue(cmd.contains("soft-reboot requested=true"))
    }

    @Test
    fun `SukiSU Nova manager is passed through and su is also looked up in ksu bin`() {
        val cmd = command(ToolSettings(managerPackage = "com.sukisu.nova"))
        assertTrue(cmd.contains("MGR_PKG='com.sukisu.nova'"))
        assertTrue(cmd.contains("/data/adb/ksu/bin/su"))
    }

    @Test
    fun `tool exit code is captured and propagated`() {
        val cmd = command(ToolSettings())
        val dollar = "$"
        assertTrue(cmd.contains("; rc=" + dollar + "?;"))
        assertTrue(cmd.contains("if [ \"" + dollar + "rc\" -ne 0 ]"))
        assertTrue(cmd.contains("exit \"" + dollar + "rc\""))
    }

    @Test
    fun `copy chain fails fast with and-and`() {
        val cmd = command(ToolSettings())
        assertTrue(cmd.contains("mkdir -p '/data/local/tmp/cve99491'"))
        /* ETXTBSY 只靠 unlink 解决：rm -f 之后 cp 建新 inode，驻留进程继续用旧 inode */
        assertTrue(cmd.contains("rm -f '/data/local/tmp/cve99491'/tool"))
        /* 绝不能 kill 驻留 holder：它占着内核侧仍被引用的槽位，杀掉会 panic */
        assertFalse(cmd.contains("kill -9"))
        assertTrue(cmd.contains("驻留进程仍在"))
        /* 拷贝仍然是 && 串联：任何一步失败都不会带着旧 tool 继续跑 */
        assertTrue(cmd.contains("&& cp '/data/local/tmp/stage'/tool"))
        assertTrue(cmd.contains("&& cp '/data/local/tmp/stage'/kernelsu.ko"))
        assertTrue(cmd.contains("&& chmod 755"))
    }

    @Test
    fun `invalid manager package is rejected before shell execution`() {
        val error = runCatching {
            command(ToolSettings(managerPackage = "me.weishu.kernelsu; rm -rf /"))
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `quote escapes single quotes`() {
        assertEquals("'a'\\''b'", Cve99491Command.quote("a'b"))
    }
    @Test
    fun `unmet goals produce exit code 4 instead of silent success`() {
        val cmd = command(ToolSettings(softReboot = true))
        /* 模块未加载 / su 未就绪 / 软重启全失败都计入 warn，并以 4 退出 */
        assertTrue(cmd.contains("warn=0; "))
        assertTrue(cmd.contains("kernelsu module not loaded"))
        assertTrue(cmd.contains("warn=1"))
        assertTrue(cmd.contains("完成但仍有未达成项"))
        assertTrue(cmd.contains("exit 4"))
        /* exit 0 只能出现在 warn 判定之后的分支末尾：exit 4 必须先于它 */
        val tail = cmd.substringAfter("soft-reboot requested=")
        val i4 = tail.indexOf("exit 4")
        val i0 = tail.lastIndexOf("exit 0")
        assertTrue("tail 缺少 exit 4", i4 >= 0)
        assertTrue("tail 缺少收尾 exit 0", i0 >= 0)
        assertTrue("exit 4 必须早于末尾 exit 0", i4 < i0)
    }

    @Test
    fun `command is valid POSIX shell`() {
        val sh = java.io.File("/bin/sh")
        org.junit.Assume.assumeTrue(sh.canExecute())
        val script = java.io.File.createTempFile("cve99491-cmd", ".sh").apply {
            writeText(command(ToolSettings(softReboot = true)))
            deleteOnExit()
        }
        val p = ProcessBuilder("/bin/sh", "-n", script.absolutePath).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        assertEquals("shell 语法错误: " + out, 0, p.exitValue())
    }

    @Test
    fun `command surfaces leftover guard module`() {
        /* 已上锁设备上 guard 没卸掉时，ksud/管理器可能被杀：必须变成可见的未达成项。 */
        val cmd = Cve99491Command.build("/data/local/tmp/stage", ToolSettings(), workDir = "/data/local/tmp/cve99491")
        assertTrue(cmd.contains("/sys/module/oplus_secure_guard_new"))
        /* legacy 模块名是另一个路径：late-load.sh 两个都卸，检查也要覆盖。 */
        assertTrue(cmd.contains("/sys/module/oplus_secure_guard "))
        assertTrue(cmd.contains("guard 已卸载"))
    }

    @Test
    fun `spread window is passed through from settings`() {
        /* 参数页保存的"喷射时间窗"必须真的进入命令行：--spread <次数> <窗口>。 */
        val settings = ToolSettings(spreadCount = 4096, spreadWindowMs = 400)
        val cmd = Cve99491Command.build("/data/local/tmp/stage", settings)
        assertTrue(cmd.contains("--spread 4096 400"))
    }

}
