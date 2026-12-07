package com.uhidroot.app.backend

import com.uhidroot.app.domain.model.ToolSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 6.1 现场反馈落成的三条防线：
 *  1. 跳过 setcon 的实验开关（setcon EFAULT 时的可用路径）；
 *  2. /dev/kmsg 面包屑 + 看门狗（硬复位后仍能知道活到第几秒）；
 *  3. 收尾的 SELinux 自检（armed failure 不恢复 initialized，必须提示用户重启）。
 */
class CommandGuardTest {

    /** 跳过 setcon 的开关已移除：它会让 shell 停在 SECINITSID_KERNEL，
     *  在 kernel 域创建的文件会落成 unlabeled（一加12 拨号闪退即由此而来）。 */
    @Test
    fun `skip setcon is gone for good`() {
        val cmd = Cve99491Command.build("/data/app/x", ToolSettings())
        assertFalse(cmd.contains("CVE99491_SKIP_SETCON"))
    }

    /** 每次运行结束都把日志复制到 /sdcard/Download/uhidroot/，方便没有 adb 的用户取回。 */
    @Test
    fun `log export is always appended`() {
        val cmd = Cve99491Command.build("/data/app/x", ToolSettings())
        assertTrue(cmd.contains("/sdcard/Download/uhidroot"))
    }

    @Test
    fun `breadcrumbs and watchdog are always present`() {
        val cmd = Cve99491Command.build("/data/app/x", ToolSettings())
        assertTrue(cmd.contains("CVE99491 run-start"))
        /* U9：pid 文件从共享的 /tmp 移到 tool 自己的 workdir，避免被别的进程
         * 覆盖后 kill 到别人的进程。断言跟着改，但仍然要求"看门狗 pid 文件
         * 必须在 workdir 下"——放回 /tmp 就等于把 U9 修的问题放回来。 */
        assertTrue(cmd.contains("/watchdog.pid"))
        assertFalse(cmd.contains("/tmp/cve99491-watchdog.pid"))
        assertTrue(cmd.contains("CVE99491 alive"))
        assertTrue(cmd.contains("CVE99491 tool-exit rc="))
    }

    @Test
    fun `selinux self check runs after the tool`() {
        val cmd = Cve99491Command.build("/data/app/x", ToolSettings())
        assertTrue(cmd.contains("/proc/self/attr/current"))
        assertTrue(cmd.contains("SELinux 上下文异常"))
        // 自检必须早于"退出码透传"，否则失败路径上看不到提示
        assertTrue(cmd.indexOf("SELinux 上下文异常") < cmd.indexOf("[fail] exploit exited rc="))
    }
}
