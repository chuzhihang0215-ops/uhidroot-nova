package com.uhidroot.app.domain.repository

import com.uhidroot.app.domain.model.KernelSnapshot
import com.uhidroot.app.domain.model.ManagerCandidate
import com.uhidroot.app.domain.model.ImportResult
import com.uhidroot.app.domain.model.ProfileEntry
import com.uhidroot.app.domain.model.ToolSettings
import com.uhidroot.app.domain.model.ParseImageResult

/**
 * 本项目对 UI 暴露的唯一仓库端口。
 *
 * 只保留 OP13 执行链需要的能力：设备/Shizuku 状态、参数与配置档、
 * boot.img/OTA 解析、执行。上游 HOCON 编辑会话、CPU 对、调试导出等
 * 已随 P2 瘦身删除。
 */
interface UhidrootRepository {

    suspend fun snapshot(): KernelSnapshot

    /* ---- App 级设置 ---- */

    fun setSafeModeEnabled(enabled: Boolean)

    fun setAllowUnvalidatedEnabled(enabled: Boolean)

    /** 自动选核用的默认核编号（最高频簇的大核）；检测失败返回 0。 */
    fun primeCore(): Int

    fun setSoftRebootEnabled(enabled: Boolean)

    /** 实验开关：跳过 setcon（6.1 现场用）。 */

    fun selectedManagerPackage(): String?

    fun setSelectedManagerPackage(pkg: String?)

    suspend fun installedManagers(): List<ManagerCandidate>

    /* ---- 参数 ---- */

    fun settings(): ToolSettings

    /** 原子更新一组工具参数，不会覆盖 safeMode/softReboot/managerPackage。 */
    fun updateSettings(values: Map<String, Long>): ToolSettings

    /* ---- 配置档 ---- */

    suspend fun profiles(): List<ProfileEntry>

    suspend fun activeProfileName(): String

    suspend fun activeProfileText(): String

    suspend fun selectProfile(name: String)

    suspend fun importProfile(name: String, text: String): ImportResult

    suspend fun deleteProfile(name: String): Boolean

    /** 返回改名后的文件名，失败返回 null。 */
    suspend fun renameProfile(oldName: String, newName: String): String?

    /** 把配置档写成 Downloads 里的 JSON 并返回分享 URI。 */
    suspend fun exportProfile(name: String): String

    /* ---- 内置档选档（UI 只读） ---- */

    /** 本机运行内核是否命中内置档；false 时执行会被释放闸门拒绝，需要先解析一次。 */
    fun activeProfileMatchesKernel(): Boolean

    /** 本机内核在内置索引里是否有对应档（决定「自动匹配」这一行能否安全切回）。 */
    fun builtinAvailable(): Boolean

    /** 内置档来源标签，例如「内置档 g9bc34d5b0c79」。 */
    fun builtinLabel(): String

    /* ---- 镜像解析 ---- */

    /** 解析用户选择的 boot.img，生成并保存一份配置档。 */
    suspend fun parseBootImage(uri: String, onLog: (String) -> Unit): ParseImageResult

    /** 从 OTA 下载链接解析：只下 boot 分区（HTTP Range），再生成配置档。 */
    suspend fun parseOtaUrl(url: String, onLog: (String) -> Unit): ParseImageResult

    /* ---- 执行 / Shizuku ---- */

    suspend fun runExploit(onLog: (String) -> Unit): Int

    fun requestShizukuPermission()

    fun setShizukuStatusListener(listener: (() -> Unit)?)

    suspend fun readDocument(uri: String): String

    fun close()
}
