package com.uhidroot.app.backend

import com.uhidroot.app.BuildConfig

import com.uhidroot.app.domain.model.ToolSettings

/**
 * 纯函数命令拼装：不碰 Android，可脱离设备做单元测试。
 *
 * 纪律：
 *  - 所有路径与包名都过单引号转义（[quote]），包名另有白名单校验；
 *  - 前置拷贝全部用 &&，失败即中止，绝不带着旧 tool 继续跑；
 *  - 保留 ./tool 的真实退出码并原样向上传递，不再被末尾 echo 覆盖为 0；
 *  - 安全模式在 ./tool 结束后直接退出，不拉起管理器、不等 su、不软重启。
 */
object Cve99491Command {

    const val WORK_DIR = "/data/local/tmp/cve99491"
    const val DEFAULT_MANAGER = "me.weishu.kernelsu"

    private val PACKAGE_NAME = Regex("^[A-Za-z0-9._]+$")
    private val MODES = listOf("real_cred", "tracefs", "no-tracefs")

    fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    fun validPackage(value: String): Boolean = PACKAGE_NAME.matches(value)

    fun build(
        stageDir: String,
        settings: ToolSettings,
        workDir: String = WORK_DIR,
    ): String {
        val manager = settings.managerPackage?.takeIf { it.isNotBlank() } ?: DEFAULT_MANAGER
        require(validPackage(manager)) { "非法管理器包名：" + manager }
        val mode = settings.mode.takeIf { it in MODES } ?: MODES.first()
        val spray = settings.spray.coerceIn(256, 65_536)
        val spread = settings.spreadCount.coerceIn(32, 65_536)
        val window = settings.spreadWindowMs.coerceIn(8, 4_096)
        val w = quote(workDir)
        val b = quote(stageDir)

        val sb = StringBuilder(1_024)
        sb.append("mkdir -p ").append(w).append(" || { echo \"[fail] mkdir\"; exit 1; }")
        /* 上一次失败可能留下"驻留 holder"进程（abort_armed_and_park 故意让它活着占住槽位）。
         * 它映射着 <workDir>/tool，直接 cp 会得到 Text file busy (ETXTBSY)。
         * 只做 unlink（rm -f）：路径消失后 cp 会创建新 inode，驻留进程继续用旧 inode。
         * 千万不要 kill 那个驻留进程——它占着内核侧仍被引用的槽位，杀掉会踩到悬空指针（实测导致内核 panic）。 */
        sb.append("; rm -f ").append(w).append("/tool ").append(w).append("/profile.json ").append(w).append("/late-load.sh ").append(w).append("/kernelsu.ko")
        /* late-load.sh 会把管理器的 libksud.so 拷成 /data/local/tmp/ksud.<pid>（5.2 MB/次）。
         * 它的 EXIT trap 理论上会删，但实测有漏（多次运行攒了 12 个 60 MB）——每次运行前兜底清一次。 */
        sb.append("; rm -f ").append(w).append("/reclaim-calib")
        /* 持久化标定档：某次跑出离谱深度（如 3136）后会被后续每次运行读入，
         * 把喷发量放大到不可控，导致"越跑越失败"且重启/重装都不恢复。 */
        sb.append("; rm -f /data/local/tmp/ksud.* 2>/dev/null")
        sb.append(" && cp ").append(b).append("/tool ").append(w).append("/tool")
        sb.append(" && cp ").append(b).append("/profile.json ").append(w).append("/profile.json")
        sb.append(" && cp ").append(b).append("/late-load.sh ").append(w).append("/late-load.sh")
        sb.append(" && cp ").append(b).append("/kernelsu.ko ").append(w).append("/kernelsu.ko")
        sb.append(" && chmod 755 ").append(w).append("/tool ").append(w).append("/late-load.sh")
        sb.append(" && cd ").append(w)
        /* 内核面包屑：硬复位后 last_kmsg/minidump 里能看到最后一条，弥补 tool.log 被复位截断。
         * /dev/kmsg 在 shell 域常被 SELinux 拒绝（2>/dev/null 吞掉即可），permissive 后通常可写。 */
        sb.append(" ; echo \"CVE99491 run-start\" > /dev/kmsg 2>/dev/null")
        sb.append(" ; ( n=0; while [ \$n -lt 40 ]; do sleep 3; n=\$((n+3)); ")
        sb.append("echo \"CVE99491 alive \${n}s\" > /dev/kmsg 2>/dev/null; done ) >/dev/null 2>&1 & ")
        /* pid 文件放 workdir 而不是 /tmp：/data/local/tmp 是 shell 可写的共享目录，
         * 别的进程可以覆盖这个 pid，随后 kill $(cat ...) 会杀掉别人的进程。 */
        sb.append("echo \$! > ").append(w).append("/watchdog.pid")
        sb.append(" ; CVE99491_SPRAY_UDP=1 CVE99491_KEEP_PERMISSIVE=1")
        sb.append(" MGR_PKG=").append(quote(manager))
        /* 运行指纹：带进 tool.log 首行（版本 + 配置档 sha8）。没有它时，
         * 现场只能靠 panic 时间硬推 boot↔运行 的对应关系，归因无法闭环。 */
        sb.append(" CVE99491_RUNMETA=\"ver=")
            .append(BuildConfig.VERSION_NAME)
            .append("(")
            .append(BuildConfig.VERSION_CODE)
            .append(") prof=\$(sha256sum profile.json 2>/dev/null | cut -c1-8)\"")
        if (settings.safeMode) {
            sb.append(" CVE99491_SHELL_CMD=").append(quote("id; getenforce"))
        } else {
            sb.append(" CVE99491_SHELL_CMD=").append(quote("sh " + workDir + "/late-load.sh"))
        }
        /* 真正的执行入口：./tool --mode=<mode> --force-fire … */
        sb.append(" ./tool --mode=").append(mode).append(" --force-fire")
        sb.append(" --spray ").append(spray)
        sb.append(" --spread ").append(spread).append(' ').append(window)
        /* 绑核：默认落在最高频簇的大核（见 CpuTopology），可被参数覆盖。 */
        if (settings.cpu >= 0) sb.append(" --cpu ").append(settings.cpu.coerceIn(0, 15))
        sb.append(" --profile ./profile.json")
        sb.append("; rc=\$?; echo \"[done] tool rc=\$rc\"; ")
        sb.append("kill \$(cat ").append(w).append("/watchdog.pid 2>/dev/null) 2>/dev/null; ")
        /* 日志导出：测试者常常没有 adb（或每次失败都要先重启才能取日志）。
         * 这里在 tool 退出的瞬间就把日志复制到 /sdcard/Download/uhidroot/，
         * 文件管理器即可取用，adb 也能直接 pull 这个目录。 */
        sb.append("mkdir -p /sdcard/Download/uhidroot 2>/dev/null; ")
        sb.append("cp ").append(w).append("/tool.log /sdcard/Download/uhidroot/tool-latest.log 2>/dev/null; ")
        sb.append("cp ").append(w).append("/tool.log /sdcard/Download/uhidroot/tool-\$(date +%m%d-%H%M%S).log 2>/dev/null; ")
        sb.append("cp ").append(w).append("/late-load.txt /sdcard/Download/uhidroot/late-load-latest.txt 2>/dev/null; ")
        sb.append("echo \"[log] 已导出到 /sdcard/Download/uhidroot/\"; ")
        sb.append("echo \"CVE99491 tool-exit rc=\$rc\" > /dev/kmsg 2>/dev/null; ")
        /* SELinux 自检：armed failure 分支不恢复 selinux_state，会留下 initialized=0，
         * 表现为系统级 unknown SID 刷屏 → init 设属性失败 → 逐渐黑屏卡死（6.1 现场实测）。 */
        sb.append("ctx=\$(cat /proc/self/attr/current 2>/dev/null); ")
        sb.append("se=\$(cat /sys/fs/selinux/enforce 2>/dev/null); ")
        sb.append("echo \"[sel] enforce=\${se:-?} ctx=\${ctx:-?}\"; warn=0; ")
        /* 成功路径恒设 CVE99491_KEEP_PERMISSIVE=1：late-load 需要 permissive 窗口，
         * 所以跑完设备就是 Permissive，重启才恢复 Enforcing。此前 UI 从未告知，
         * 用户看到 getenforce=Permissive 会以为是提权失败或系统异常。 */
        sb.append("if [ \"\${se:-1}\" = 0 ]; then ")
        sb.append("echo \"[i] SELinux 当前为 Permissive（late-load 需要，重启后恢复 Enforcing）\"; fi; ")
        sb.append("case \"\$ctx\" in u:*) ;; *) ")
        sb.append("echo \"[warn] SELinux 上下文异常（\${ctx:-空}）：本 boot 的 selinux_state 可能未恢复(initialized=0)，")
        sb.append("请立即重启手机，否则系统会逐渐卡死\"; warn=1;; esac; ")
        /* 失败时可能留下"驻留 holder"（故意占住槽位）。它不该被杀（会踩悬空指针），
         * 但也意味着这颗 boot 不能再跑：提示用户重启。 */
        sb.append("h=''; for p in \$(pidof tool 2>/dev/null); do ")
        sb.append("[ \"\$(readlink /proc/\$p/exe 2>/dev/null)\" = \"").append(workDir).append("/tool\" ] && h=\"\$h \$p\"; done; ")
        sb.append("if [ -n \"\$h\" ]; then echo \"[warn] 驻留进程仍在(\$h)：请重启手机后再试，不要直接重试\"; fi; ")

        sb.append("if [ \"\$rc\" -ne 0 ]; then echo \"[fail] exploit exited rc=\$rc\"; exit \"\$rc\"; fi; ")
        /* 已上锁设备：guard 若没被 late-load.sh 卸掉，后续 ksud/管理器进程可能被杀。
         * 这里把它变成可见的未达成项（退出码 4），而不是安静地"完成"。 */
        sb.append("if [ -d /sys/module/oplus_secure_guard_new ] || [ -d /sys/module/oplus_secure_guard ]; then ")
        sb.append("echo \"[warn] oplus_secure_guard 仍在（已上锁设备上可能杀掉后续进程）\"; warn=1; ")
        sb.append("else echo \"[done] guard 已卸载\"; fi; ")

        if (settings.safeMode) {
            /* 安全模式同样可能遇到 guard 未卸掉：先把 warn 反映到退出码，再退出。 */
            sb.append("if [ \"\$warn\" -ne 0 ]; then echo \"[warn] safe mode: 完成但存在未达成项\"; exit 4; fi; ")
            sb.append("echo \"[done] safe mode: manager handover skipped\"; exit 0")
            return sb.toString()
        }

        sb.append("monkey -p ").append(quote(manager))
        sb.append(" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1")
        sb.append(" || am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p ")
        sb.append(quote(manager)).append(" >/dev/null 2>&1; ")
        sb.append("k=\$(grep -c ^kernelsu /proc/modules); ")
        sb.append("if [ \"\$k\" -eq 0 ]; then echo \"[warn] kernelsu module not loaded\"; warn=1; ")
        sb.append("else echo \"[done] kernelsu=\$k\"; fi; ")
        sb.append("n=0; while [ \$n -lt 25 ] && [ ! -x /system/bin/su ] && [ ! -x /data/adb/ksu/bin/su ]; do sleep 1; n=\$((n+1)); done; ")
        sb.append("if [ -x /system/bin/su ] || [ -x /data/adb/ksu/bin/su ]; then echo \"[done] su ready\"; ")
        sb.append("else echo \"[warn] su 未就绪：若管理器里开启了「限制 shell」(shell_su_adb_only)，可能是误报\"; warn=1; fi; ")
        if (settings.softReboot) {
            /* 软重启必须在 su 域里做：shell 域既 stat 不到 /data/adb，也写不了 ctl.*。
             * 回归教训：曾把固定的 `su -c '/data/adb/ksu/bin/ksud soft-reboot'` 换成
             * "先以 shell 身份探测 ksud 路径"，而 shell 对 /data/adb 无权限 → K 永远为空，
             * 于是每次都退到 setprop 分支，表现为"自动软重启失效"。现在按基线写法来：
             * 固定路径交给 su 执行，失败再退 setprop。 */
            sb.append("if [ -f ").append(w).append("/soft-reboot.flag ]; then ")
            sb.append("echo \"[done] soft reboot already issued by late-load\"; ")
            sb.append("elif [ -x /system/bin/su ] || [ -x /data/adb/ksu/bin/su ]; then ")
            sb.append("sbrc=127; K=''; ")
            sb.append("for c in /data/adb/ksu/bin/ksud /data/adb/ksud; do ")
            sb.append("su -c \"\$c soft-reboot\" >/dev/null 2>&1; sbrc=\$?; ")
            sb.append("[ \"\$sbrc\" -eq 0 ] && { K=\$c; break; }; done; ")
            sb.append("if [ \"\$sbrc\" -eq 0 ]; then echo \"[done] soft-reboot rc=0 via \$K\"; ")
            sb.append("else echo \"[warn] ksud soft-reboot failed rc=\$sbrc; fallback ctl.restart zygote\"; ")
            sb.append("su -c 'setprop ctl.restart zygote'; zrc=\$?; ")
            sb.append("if [ \"\$zrc\" -eq 0 ]; then echo \"[done] soft-reboot via ctl.restart zygote\"; ")
            sb.append("else echo \"[warn] ctl.restart zygote rc=\$zrc\"; warn=1; fi; fi; ")
            sb.append("else echo \"[warn] su 未就绪：若管理器里开启了「限制 shell」(shell_su_adb_only)，可能是误报\"; warn=1; fi; ")
        }
        sb.append("echo \"[done] soft-reboot requested=").append(settings.softReboot).append("\"; ")
        /* 退出码不再无条件 0：任一可达性目标未达成（模块未加载 / su 未就绪 / 软重启全失败）
         * 都以 4 退出，避免 App 显示"完成"而实际没达到效果。 */
        sb.append("if [ \"\$warn\" -ne 0 ]; then echo \"[warn] 完成但仍有未达成项（退出码=4）\"; exit 4; fi; ")
        sb.append("exit 0")
        return sb.toString()
    }
}
