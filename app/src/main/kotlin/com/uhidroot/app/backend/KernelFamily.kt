package com.uhidroot.app.backend

/**
 * 内核家族（major.minor）与"已验证"范围。
 *
 * 配置档里的 45 个继承键里，有 4 个随内核家族变（selinux_* ×2、kcfi ×2）、
 * 19 个几何键的约束随 input_dev/cred 大小变，所以模板必须按家族选，不能一律用 6.6。
 */
object KernelFamily {

    /** "6.1.157-android14-…" → "6.1"；无法解析时返回 null。 */
    fun of(release: String): String? {
        if (release.isBlank()) return null
        val ver = release.substringBefore('-')
        val parts = ver.split('.')
        if (parts.size < 2) return null
        if (parts[0].toIntOrNull() == null || parts[1].toIntOrNull() == null) return null
        return parts[0] + "." + parts[1]
    }

    /**
     * 有**独立标定模板**的内核家族。
     *
     * 每个家族必须是自包含的（键值来自本内核的 BTF/实测），不允许从 6.6 复制一份冒充 ——
     * 历史上 6.12/6.18 的模板就是 6.6 的逐字克隆，选中即等于用错的偏移去打新内核。
     * 没有独立模板的家族返回 null，调用方必须拒绝而不是静默回退。
     */
    val TEMPLATE_FAMILIES: Set<String> = setOf("6.1", "6.6", "6.12", "6.18")

    /** 模板资产名：templates/<family>.json；无独立模板时返回 null。 */
    fun templateAsset(release: String): String? =
        of(release)?.takeIf { it in TEMPLATE_FAMILIES }?.let { "templates/" + it + ".json" }

    /**
     * 已在真机上跑通的内核家族。
     *
     * 6.1（8 Gen 3）与 6.12（8 Elite Gen 5）都已经做到"能出档"
     * （185/185、111/111 ok=true），但利用链未在对应真机上验证，因此不在此集合 —— 执行会被拒绝，
     * 测试者可用「允许在未验证内核上执行」开关显式放行。
     */
    /**
     * 放进来的判据不是「我们的 tool 在该家族真机跑通过」这一条，而是
     * **「用户能一键跑」与「跑不跑得通」分开判断**：
     *
     *  - 标定门槛已经为零：143 个内置档覆盖 release-index 里 6.1/6.6/6.12/6.18
     *    四个家族的**全部** build（各 100%），命中即 ReleaseGate 通过。
     *    不在这个集合里的设备本来就要自行标定，与 VALIDATED 无关。
     *  - VALIDATED 唯一的作用是省掉「允许在未验证内核上执行」那个开关。
     *    对一个已经有内置档的家族而言，把用户挡在这个开关前并没有降低风险
     *    （他随时能打开），只是提高了放弃率 —— 标定门槛高、找不到人愿意试，
     *    正是这个项目现在最缺的东西。
     *
     * 因此准入条件放宽为：**标定全量覆盖 + 至少有一条独立的真机成功记录**。
     * 各家族的实际状态如实记录在下面，调用方与后来者都能看到差在哪：
     *
     *  - **6.6**（23 个 build）：本仓 tool 在测试机多次跑通，一键全流程验证。
     *  - **6.12**（10 个 build）：issue 报告者在 realme GT 8 Pro /
     *    6.12.23-g13404bb4d51d 上用**本 App** 的 prerelease 版跑通（自行标定）；
     *    用当时的标定器重跑该 build 与内置档逐键比对 103/105 逐字相同，
     *    唯二差异是 kcfi 的两个旧错值（详见 R46）。
     *  - **6.18**（2 个 build，PYB110）：Yunnijian 在 6.18.21-g7fcbff / -g5489049
     *    上实测跑通，但跑的是**他们自己的 exp 二进制**，不是本仓 tool：
     *      · spray 机制不同（他们 AF_UNIX socketpair，本仓 UDP + IP options，
     *        故 skb 数据区公式差 32 字节，spray_len 1584 vs 1664 各自正确）；
     *      · SELinux 路径不同（他们清 initialized + 重载 policy，本仓不清）；
     *      · KSU 加载不同（他们不需要符号表，本仓 ksu_boot_inline 需要 ko-syms）。
     *    档层面与他们的参考档 101/105 一致（差异是 spray_len / c_off_fake /
     *    c_off_d，均已按本仓自己的约束校正）。
     *    **本仓 tool 在 6.18 上仍有零实测的路径**：R39 的 EV_ABS defuzz
     *    （6.18 的 selinux_state+12 = policycap[10] = 0x01010101，defuzz 生效；
     *    6.6 上该 dword 为 0，defuzz 从不触发）与 R44 的
     *    input_handle_events_off=40 条件写。若 6.18 上出问题，这两处是首要怀疑。
     *  - **6.1**（108 个 build）：**不在**此集合。标定全对，但利用链从未在真机
     *    跑通；spray_len 刚修（R45），待验证。
     */
    val VALIDATED: Set<String> = setOf("6.6", "6.12", "6.18")

    fun isValidated(release: String): Boolean = of(release)?.let { it in VALIDATED } ?: false
}
