package com.uhidroot.app.backend

/**
 * 配置档与本机内核的一致性闸门（纯函数，便于单测）。
 *
 * tool 会在启动后才报 release mismatch —— 那次运行等于白跑（还会消耗一次开机内的
 * fire 机会），所以要在执行前用 uname -r 先比对。
 */
object ReleaseGate {

    enum class Verdict {
        /** 一致，或任一侧为空（拿不到运行内核时不阻断） */
        OK,

        /** 明确不一致：拒绝执行 */
        MISMATCH,
    }

    fun evaluate(runningRelease: String, profileRelease: String): Verdict =
        if (runningRelease.isNotEmpty() && profileRelease.isNotEmpty() && runningRelease != profileRelease) {
            Verdict.MISMATCH
        } else {
            Verdict.OK
        }
}
