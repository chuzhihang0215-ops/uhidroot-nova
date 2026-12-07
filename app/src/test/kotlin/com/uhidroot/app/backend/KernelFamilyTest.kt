package com.uhidroot.app.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KernelFamilyTest {

    @Test
    fun `parses major minor from release`() {
        assertEquals("6.6", KernelFamily.of("6.6.118-android15-8-g9bc34d5b0c79-abogki537459655-4k"))
        assertEquals("6.1", KernelFamily.of("6.1.157-android14-11-o-gbb683b321e0c"))
        assertEquals("6.12", KernelFamily.of("6.12.69-android16-6-g5fd39602326e-ab16372235-4k"))
    }

    @Test
    fun `rejects malformed or empty releases`() {
        assertNull(KernelFamily.of(""))
        assertNull(KernelFamily.of("unknown"))
        assertNull(KernelFamily.of("6-x"))
    }

    @Test
    fun `6_6 6_12 and 6_18 are validated`() {
        assertTrue(KernelFamily.isValidated("6.6.30-android15-8-gc6f5283046c6-ab12364222-4k"))
        /* 6.12：issue 报告者在 realme GT 8 Pro / 6.12.23-g13404bb4d51d 上用
         * **本 App** 的 prerelease 版真机跑通（自行标定）。用当时的标定器
         * （386fbe0）重跑该 build 与内置档逐键比对：105 个共同键中 103 个
         * 完全一致，唯二差异是 kcfi 的两个旧错值（R46）。 */
        assertTrue(KernelFamily.isValidated("6.12.69-android16-6-g5fd39602326e-ab16372235-4k"))
        assertTrue(KernelFamily.isValidated("6.12.23-android16-5-g13404bb4d51d-ab14275538-4k"))
        /* 6.18：Yunnijian 在 6.18.21-g7fcbff / -g5489049 上实测跑通，但跑的是
         * 他们自己的 exp 二进制（spray 用 AF_UNIX、SELinux 清 initialized、
         * KSU 不需符号表，均与本仓不同）。准入判据见 KernelFamily.VALIDATED
         * 的注释：标定全量覆盖 + 有独立真机成功记录，而非「本仓 tool 跑通」。 */
        assertTrue(KernelFamily.isValidated("6.18.21-android17-5-g7fcbffcad3e1-ab16353812-4k"))
        /* 6.1：标定 108/108 全对，但利用链从未在真机跑通（spray_len 刚由 R45
         * 修正，待验证），所以仍不在 VALIDATED。 */
        assertFalse(KernelFamily.isValidated("6.1.157-android14-11-o-gbb683b321e0c"))
        assertFalse(KernelFamily.isValidated(""))
    }

    @Test
    fun `template asset follows the family`() {
        assertEquals("templates/6.1.json", KernelFamily.templateAsset("6.1.157-android14-11-o-gbb683b321e0c"))
        assertEquals("templates/6.6.json", KernelFamily.templateAsset("6.6.118-android15-8-g9bc34d5b0c79-abogki537459655-4k"))
        /* 6.12（10 个 build，四个 minor）与 6.18（PYB110 2 个 build）都已用各自
         * 的 boot.img 独立标定出模板，不再是 6.6 的克隆。 */
        assertEquals("templates/6.12.json", KernelFamily.templateAsset("6.12.69-android16-6-g5fd39602326e-ab16372235-4k"))
        assertEquals("templates/6.18.json", KernelFamily.templateAsset("6.18.21-android17-5-g7fcbffcad3e1-ab16353812-4k"))
        assertNull(KernelFamily.templateAsset(""))
    }

    @Test
    fun `templates must not be clones of each other`() {
        /* 每个内核家族的模板必须自包含。历史上 templates/6.12.json 与 6.18.json
         * 与 6.6 逐字相同，选中即等于把 6.6 的偏移当新内核的用。 */
        fun dir(name: String) = listOf(java.io.File("src/main/assets/" + name), java.io.File("app/src/main/assets/" + name))
            .firstOrNull { it.isDirectory } ?: error("找不到 " + name)
        val files = dir("templates").listFiles { f -> f.name.endsWith(".json") }!!.sortedBy { it.name }
        assertTrue("模板文件过少: " + files.map { it.name }, files.size >= 2)
        val texts = files.associate { it.name to it.readText() }
        for (a in texts.keys) for (b in texts.keys) {
            if (a >= b) continue
            assertNotEquals("模板 $a 与 $b 完全相同（疑似复制冒充）", texts[a], texts[b])
        }
        val families = files.map { it.name.removeSuffix(".json") }.toSet()
        assertEquals("资产里的模板应与 TEMPLATE_FAMILIES 一致", KernelFamily.TEMPLATE_FAMILIES, families)
    }
}
