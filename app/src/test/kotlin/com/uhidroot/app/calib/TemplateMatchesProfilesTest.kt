package com.uhidroot.app.calib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 模板必须与同家族的真机标定档**在结构体键上一致**。
 *
 * 历史事故：templates/6.1.json 是从 6.6 复制来的，只改了 cred_bytes=176，
 * 而 ts_off_cred / cred_uid_off / cred_security_off / cred_cap_permitted_off 全是 6.6 的值
 * （2080/8/128/56）。一旦某台 6.1 设备的 build 没有对应内置档、退回模板，
 * 就会拿着 6.6 的偏移去写 6.1 的 cred —— 症状正是"能提权但随即崩溃"。
 *
 * 已用 6.1.118 的实测档校正模板，并用本用例锁死，防止再被覆盖成 6.6 的值。
 */
class TemplateMatchesProfilesTest {

    private fun assets(): File =
        listOf(File("src/main/assets"), File("app/src/main/assets")).firstOrNull { it.isDirectory }
            ?: error("找不到 assets 目录")

    /** 平铺 JSON，用正则取值即可（键值都是标量），避免引入额外依赖。 */
    private fun readJson(f: File): Map<String, String> {
        val re = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(\"([^\"]*)\"|[^,}\\s]+)")
        val out = LinkedHashMap<String, String>()
        for (m in re.findAll(f.readText())) {
            val raw = m.groupValues[2]
            out[m.groupValues[1]] = if (raw.startsWith("\"")) m.groupValues[3] else raw
        }
        return out
    }

    @Test
    fun `every template agrees with its family field profiles on struct offsets`() {
        val keys = listOf(
            "ts_off_cred", "ts_off_real_cred", "ts_off_comm",
            "cred_bytes", "cred_uid_off", "cred_euid_off", "cred_security_off",
            "cred_cap_permitted_off", "cred_cap_effective_off", "cred_cap_bset_off",
            "cred_securebits_off", "cred_user_off", "cred_user_ns_off", "cred_rcu_off",
            "selinux_enforcing_off", "selinux_initialized_off",
            "input_dev_size", "input_dev_vals_off", "input_dev_max_vals_off",
            "input_handle_size", "input_handle_dev_off", "input_handle_handler_off",
            "uhid_rd_data_off",
        )
        val all = File(assets(), "profiles")
            .listFiles { f -> f.name.endsWith(".json") && f.name != "index.json" }!!
            .map { readJson(it) }
        val bad = ArrayList<String>()
        val templates = File(assets(), "templates").listFiles { f -> f.name.endsWith(".json") }!!
        assertTrue("模板过少: " + templates.size, templates.size >= 2)
        for (tf in templates) {
            val fam = tf.name.removeSuffix(".json")
            val tpl = readJson(tf)
            val profiles = all.filter { (it["release"] ?: "").startsWith(fam + ".") }
            /* 门槛按家族的实际 build 覆盖区分：
             *   6.1  = 107 个 build、6.6 = 23 个 build（全量标定）→ 10
             *   6.12 = 10 个 build（6.12.23/.38/.58/.69 四个 minor）→ 10
             *   6.18 = 2 个 build（PYB110 g7fcbff / gf957acc）→ 2
             * 阈值仍要求"至少 2 个互相印证"，避免单个档自证。 */
            val minProfiles = if (fam == "6.18") 2 else 10
            assertTrue(
                fam + " 缺少同家族内置档（需要 >= " + minProfiles + "，实际 " + profiles.size + "）",
                profiles.size >= minProfiles,
            )
            for (k in keys) {
                val want = profiles.map { it[k] }.distinct()
                assertEquals(fam + " 内置档里 " + k + " 不唯一: " + want, 1, want.size)
                if (tpl[k] != want.first())
                    bad.add(fam + "/" + k + ": template=" + tpl[k] + " profile=" + want.first())
            }
        }
        assertEquals("模板与实测档不一致：\n" + bad.joinToString("\n"), 0, bad.size)
    }
}
