package com.uhidroot.app.domain.model

/** 已安装的 root 管理器候选。 */
data class ManagerCandidate(
    val packageName: String,
    val label: String,
    val hasKsud: Boolean,
    val builtin: Boolean,
)

/** 主页与执行前检查需要的设备/权限状态。 */
data class KernelSnapshot(
    val deviceName: String,
    val kernelRelease: String,
    val socName: String = "",
    val safeModeEnabled: Boolean = false,
    val softRebootEnabled: Boolean = false,
    val allowUnvalidatedEnabled: Boolean = false,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
)

enum class ShizukuStatus { NOT_REQUIRED, NOT_RUNNING, PERMISSION_REQUIRED, READY }

enum class LogTone { Default, Error, Success, Warning, Progress, Kotlin, Shizuku }

data class LogEntry(val text: String, val tone: LogTone)

/** 参数页里的一个可编辑字段。 */
data class ExecutionFieldValue(
    val path: String,
    val value: Long,
    /** 允许范围；null 表示没有额外约束。 */
    val minValue: Long? = null,
    val maxValue: Long? = null,
)

/** 一个用户导入的配置档文件。 */
data class UserProfileFile(
    val name: String,
    val releases: List<String>,
    val importedAt: Long,
    val sizeBytes: Long,
    val parseError: Boolean,
)

/** 解析 boot.img 生成配置档的结果。 */
data class ParseImageResult(
    val ok: Boolean,
    val name: String?,
    val release: String?,
    val problems: List<String> = emptyList(),
    /** 是否已自动设为当前配置档（只有"命中内置档 + 已验证"才为 true）。 */
    val autoActivated: Boolean = false,
)
