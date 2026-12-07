package com.uhidroot.app.domain.model

/** 本项目的可调参数（对应 tool 的命令行与交接脚本的开关）。 */
data class ToolSettings(
    val spray: Int = 4096,
    val spreadCount: Int = 4096,
    val spreadWindowMs: Int = 300,
    val mode: String = "real_cred",
    /** App 级开关：只取临时 root，不加载 root 管理器模块（安全模式）。 */
    val safeMode: Boolean = false,
    /** App 级开关：加载完成后自动执行用户态重启。 */
    val softReboot: Boolean = false,
    /**
     * 测试开关：允许在内核家族未真机验证时执行。
     *
     * 默认关闭 —— 未验证家族的利用链可能让内核 panic 并自动重启（8g3 实测连崩 5 次）。
     * 预发布版给测试者用：打开后才能执行，日志里会标注高风险。
     */
    val allowUnvalidated: Boolean = false,
    /**
     * 实验开关：跳过 setcon，直接在 permissive 下 exec sh。
     *
     * 6.1 现场实测：swap 成功后 setcon 报 EFAULT，进程停在 kernel 域，
     * 随后走 armed failure 退出且未恢复 selinux_state → 系统进入"无策略"状态并卡死。
     * 打开后用 skip-setcon 路径完成链路（不切换域）。
     */
    /** 指定要注册的根管理器包名；null = 默认 me.weishu.kernelsu。 */
    val managerPackage: String? = null,
    /** 执行绑定的 CPU 核；-1 = 自动（最高频簇的大核）。 */
    val cpu: Int = -1,
)

/** 一个可用的内核参数档（内置或用户导入）。 */
data class ProfileEntry(
    val name: String,
    val builtin: Boolean,
    val sizeBytes: Long,
    val importedAt: Long,
    val releases: List<String>,
    val problems: List<String>,
)

/** 导入/重命名结果。 */
sealed interface ImportResult {
    data class Ok(val name: String) : ImportResult
    data class Failed(val reason: String) : ImportResult
}

/** 参数（ToolSettings）与界面可编辑字段（ExecutionFieldValue）之间的映射。 */
object ToolFields {
    /** 参数路径的统一前缀；编辑入口用它做守卫，避免前缀与键名各写一份。 */
    const val PREFIX = "uhidroot.tool."
    const val SPRAY = PREFIX + "spray"
    const val SPREAD_COUNT = PREFIX + "spread_count"
    const val SPREAD_WINDOW = PREFIX + "spread_window_ms"
    const val MODE = PREFIX + "mode"
    const val CPU = PREFIX + "cpu"

    /** UI 取值范围上限（实际核数由拓扑检测决定）。 */
    const val CPU_MAX = 15

    val Modes = listOf("real_cred", "tracefs", "no-tracefs")

    fun fields(settings: ToolSettings, cpuDefault: Int = 0): List<ExecutionFieldValue> = listOf(
        ExecutionFieldValue(SPRAY, settings.spray.toLong(), 256, 65_536),
        ExecutionFieldValue(SPREAD_COUNT, settings.spreadCount.toLong(), 32, 65_536),
        ExecutionFieldValue(SPREAD_WINDOW, settings.spreadWindowMs.toLong(), 8, 4_096),
        ExecutionFieldValue(
            MODE,
            Modes.indexOf(settings.mode).coerceAtLeast(0).toLong(),
            0,
            (Modes.size - 1).toLong(),
        ),
        ExecutionFieldValue(
            CPU,
            (if (settings.cpu >= 0) settings.cpu else cpuDefault).toLong(),
            0,
            CPU_MAX.toLong(),
        ),
    )

    fun apply(values: Map<String, Long>, base: ToolSettings): ToolSettings {
        fun pick(path: String, current: Int): Int = values[path]?.toInt() ?: current
        val modeIndex = pick(MODE, Modes.indexOf(base.mode).coerceAtLeast(0))
        return base.copy(
            /* 范围校验在保存入口完成；这里只做纯映射，执行端仍有最终 clamp。 */
            spray = pick(SPRAY, base.spray),
            spreadCount = pick(SPREAD_COUNT, base.spreadCount),
            spreadWindowMs = pick(SPREAD_WINDOW, base.spreadWindowMs),
            mode = Modes.getOrElse(modeIndex) { Modes.first() },
            cpu = pick(CPU, if (base.cpu >= 0) base.cpu else 0),
        )
    }
}
