package com.uhidroot.app.backend

/**
 * CPU 簇识别：按 `cpuinfo_max_freq` 聚类，默认选中最高频簇的大核。
 *
 * 与界面参考实现（ghostlock-app）一致：读 `/sys/devices/system/cpu/online`，
 * 按 max_freq 分簇、降序排列，默认落在最高频簇。
 *
 * 实测一加 13（8 Elite）：cpu0..5 = 3532800 kHz，cpu6..7 = 4320000 kHz（超大核）；
 * 绑超大核比默认 cpu0 快约 14%。8 Gen 3 上 cpu0 是小核（A520），差距更大。
 */
object CpuTopology {

    data class Cluster(val maxKHz: Long, val cpus: List<Int>)

    /** "/sys/devices/system/cpu/online" 的 "0-5,7" 形式。 */
    fun parseOnline(raw: String): List<Int> = raw.split(',').flatMap { part ->
        val range = part.trim().split('-').mapNotNull { it.toIntOrNull() }
        when (range.size) {
            1 -> range
            2 -> if (range[0] <= range[1]) (range[0]..range[1]).toList() else emptyList()
            else -> emptyList()
        }
    }.distinct().sorted()

    /** 按最高频降序分簇；读不到频率的核（<=0）被忽略。 */
    fun clusters(online: List<Int>, maxKHz: (Int) -> Long): List<Cluster> =
        online.map { it to maxKHz(it) }
            .filter { it.second > 0 }
            .groupBy({ it.second }, { it.first })
            .map { (freq, cpus) -> Cluster(freq, cpus.sorted()) }
            .sortedByDescending { it.maxKHz }

    /** 默认执行核：最高频簇里编号最大的核（8e → 7，8g3 → 7/X4）。 */
    fun primeCore(online: List<Int>, maxKHz: (Int) -> Long): Int? =
        clusters(online, maxKHz).firstOrNull()?.cpus?.lastOrNull()

    /** 日志/提示用的描述，例如 "cpu7 · 4320 MHz"。 */
    fun label(core: Int, maxKHz: Long): String =
        if (maxKHz > 0) "cpu" + core + " · " + (maxKHz / 1000) + " MHz" else "cpu" + core
}

/** 设备侧读取（sysfs）；与纯逻辑分开，方便单测。 */
object CpuProbe {

    fun onlineCpus(): List<Int> =
        CpuTopology.parseOnline(read("/sys/devices/system/cpu/online")).ifEmpty { (0..7).toList() }

    fun maxFreqKHz(cpu: Int): Long =
        read("/sys/devices/system/cpu/cpu" + cpu + "/cpufreq/cpuinfo_max_freq").trim().toLongOrNull() ?: -1L

    /** 默认执行核；检测失败返回 0。 */
    fun primeCore(): Int = CpuTopology.primeCore(onlineCpus(), ::maxFreqKHz) ?: 0

    fun label(core: Int): String = CpuTopology.label(core, maxFreqKHz(core))

    private fun read(path: String): String =
        runCatching { java.io.File(path).takeIf { it.isFile }?.readText().orEmpty() }.getOrDefault("")
}
