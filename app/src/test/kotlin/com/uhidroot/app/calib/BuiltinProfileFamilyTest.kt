package com.uhidroot.app.calib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 内置档的「内核家族断言」必须成立：v6.4 起 checkreqprot 被移除、initialized 从 +2
 * 移到 +1，档里的 selinux_initialized_off 必须与 release 的家族一致。
 *
 * 注意：这里只断言家族规则。校验器还有其它规则（例如 spray_len >= input_dev_size），
 * 现有内置档里有一批不满足 —— 那是既有问题，单独跟踪（见 README/issue），
 * 不能让它把这条更关键的一致性检查淹掉。
 */
class BuiltinProfileFamilyTest {

    private fun assetsDir(): File =
        listOf(File("src/main/assets"), File("app/src/main/assets")).firstOrNull { it.isDirectory }
            ?: error("找不到 assets 目录")

    private fun profiles(): List<File> =
        File(assetsDir(), "profiles").listFiles { f ->
            f.name.endsWith(".json") && f.name != "index.json"
        }!!.sortedBy { it.name }

    @Test
    fun `no builtin profile violates the kernel family rule`() {
        val files = profiles()
        assertTrue("内置档过少: " + files.size, files.size > 100)
        val bad = ArrayList<String>()
        for (f in files) {
            val problems = WacomCalib.validate(f.readText(), udpSpray = true)
                .filter { it.contains("selinux_initialized_off must be") }
            if (problems.isNotEmpty()) bad.add(f.name + ": " + problems.joinToString("; "))
        }
        assertEquals("家族规则被违反：\n" + bad.joinToString("\n"), 0, bad.size)
    }

    @Test
    fun `family assertion rejects a cross-family profile`() {
        val src = File(assetsDir(), "profiles/g9bc34d5b0c79.json")
        assertTrue("缺少 6.6 内置档", src.isFile)
        val json = src.readText().replace("\"release\": \"6.6", "\"release\": \"6.1")
        val problems = WacomCalib.validate(json, udpSpray = true)
        assertTrue("跨家族档未被拒绝: " + problems, problems.any { it.contains("selinux_initialized_off must be") })
    }

    @Test
    fun `every builtin profile passes validation under the UDP spray`() {
        /* 内置档是按 UDP 喷射标定的（payload 1584 + 48 字节 UDP 头 = 1632 = input_dev_size），
         * 而 App 执行时固定带 CVE99491_SPRAY_UDP=1，所以判据必须用 udpSpray=true。
         * 用默认的 false 会得到 23 份"假失败" —— 这正是之前那次误报的来源。 */
        val bad = ArrayList<String>()
        for (f in profiles()) {
            val problems = WacomCalib.validate(f.readText(), udpSpray = true)
            if (problems.isNotEmpty()) bad.add(f.name + ": " + problems.joinToString("; "))
        }
        assertEquals("以下内置档在 UDP 口径下仍未通过：\n" + bad.joinToString("\n"), 0, bad.size)
    }
}
