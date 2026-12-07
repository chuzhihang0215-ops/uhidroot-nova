package com.uhidroot.app.shizuku

import android.content.pm.PackageManager
import android.os.Process
import com.uhidroot.app.domain.model.ShizukuStatus
import rikka.shizuku.Shizuku

/**
 * 唯一的 Shizuku 就绪判据：UI 状态与后端执行都走这里，
 * 避免「界面显示未运行、后端认为就绪」的两套标准。
 */
object ShizukuAccess {

    fun status(): ShizukuStatus = try {
        when {
            !Shizuku.pingBinder() -> ShizukuStatus.NOT_RUNNING
            Shizuku.getUid() != Process.SHELL_UID -> ShizukuStatus.NOT_RUNNING
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED ->
                ShizukuStatus.PERMISSION_REQUIRED

            else -> ShizukuStatus.READY
        }
    } catch (_: Throwable) {
        ShizukuStatus.NOT_RUNNING
    }

    /** Shizuku server uid；-1 表示 binder 不可用。用于把「以 root 启动」说清楚。 */
    fun serverUid(): Int = runCatching { Shizuku.getUid() }.getOrDefault(-1)

    fun requestPermission(requestCode: Int) {
        runCatching {
            if (Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
            ) {
                Shizuku.requestPermission(requestCode)
            }
        }
    }
}
