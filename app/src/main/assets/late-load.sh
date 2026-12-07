#!/system/bin/sh
# KSU handover, modelled on ExtractKit-99491 payload/src/ksu_stage.sh (7.12 real-device log)
# and ghostlock-app/src/core/attack/ops.cpp.  Runs as uid 0 in the KERNEL domain.
OUT=${OUT:-/data/local/tmp/cve99491/late-load.txt}
MGR_PKG=${MGR_PKG:-me.weishu.kernelsu}

# The log directory must exist before the first redirection: on a clean device
# mksh aborts a command whose stdout cannot be opened, which used to make
# "ksud late-load" silently never start.
mkdir -p "$(dirname "$OUT")" 2>/dev/null
rm -f "$OUT" 2>/dev/null; touch "$OUT" 2>/dev/null; chmod 666 "$OUT" 2>/dev/null
log() { echo "$*" 2>/dev/null | tee -a "$OUT"; chmod 666 "$OUT" 2>/dev/null; }

# ---- cleanup: temporary ksud copy + module_sig_enforce restore -----------------
SIGF=/proc/sys/kernel/module_sig_enforce
SIGV=""
KS_TMP=""
EXTRACTED_KO=""
KPTR_OLD=""
DMESG_OLD=""
cleanup() {
    [ -n "$KS_TMP" ] && rm -f "$KS_TMP" 2>/dev/null
    [ -n "$EXTRACTED_KO" ] && rm -f "$EXTRACTED_KO" 2>/dev/null
    if [ -n "$SIGV" ] && [ -e "$SIGF" ]; then
        echo "$SIGV" > "$SIGF" 2>/dev/null
        log "[*] module_sig_enforce restored=$SIGV"
    fi
    if [ -n "$KPTR_OLD" ]; then
        echo "$KPTR_OLD" > /proc/sys/kernel/kptr_restrict 2>/dev/null
    fi
    if [ -n "$DMESG_OLD" ]; then
        echo "$DMESG_OLD" > /proc/sys/kernel/dmesg_restrict 2>/dev/null
    fi
}
# ---- 卸载 OPLUS 防 root 遥测模块（放在最前面：拿到 root 到卸载之间是唯一暴露窗口）。
# 已上锁设备实测：root_check 在提权瞬间就发一次 kevent（dmesg: "detect abnormal
# current_uid not 0 so need kill"），userspace 的 exsystemservice 随后可能杀进程/重启。
# 这里把 rmmod 提到 log/trap 之前，把窗口压到最小；失败则明确写出（后续 ksud 可能被杀）。
if [ "$(id -u)" = "0" ]; then
    for _m in oplus_secure_guard_new oplus_secure_guard; do
        [ -d "/sys/module/$_m" ] || continue
        if rmmod "$_m" 2>/dev/null; then log "[*] guard unloaded: $_m"
        else log "[!] guard 卸载失败：$_m（仍加载，ksud 可能被其杀掉）"; fi
    done
    log "[*] guard left: $(ls /sys/module 2>/dev/null | grep -c oplus_secure_guard)"
fi
trap cleanup EXIT
trap 'cleanup; exit 1' INT TERM HUP

log "=== $(date) ==="
log "[id] $(id 2>&1 | head -1) attr=$(cat /proc/self/attr/current 2>/dev/null) enforce=$(getenforce 2>/dev/null)"

# ---- SELinux: READ ONLY.  This script used to be a second writer of
# /sys/fs/selinux/enforce ("re-assert permissive"), which raced the tool's own
# restore: it could either fail (needs SECURITY__SETENFORCE, which a kernel-SID
# process may not have) or, worse, push the device back to permissive AFTER
# the tool had deliberately restored enforcing=1.
#
# The tool is the single writer of the policy head.  If enforce is not
# Permissive here, that is a fact to report, not something to paper over: the
# kernel-side permissive window is the tool's job and it is already open when
# a successful run reaches this script.
if [ "$(getenforce 2>/dev/null)" != "Permissive" ]; then
    log "[!] enforce=$(getenforce 2>/dev/null): tool left the policy enforcing; NOT re-asserting (single writer)"
fi
log "[*] enforce=$(getenforce 2>/dev/null) (read-only here)"

# ---- kmi, e.g. 6.6.118-android15-8-g... -> android15-6.6
REL=$(uname -r)
ANDV=$(echo "$REL" | sed -n "s/.*-android\([0-9]*\).*/\1/p")
KVER=$(echo "$REL" | sed -n "s/^\([0-9]*\.[0-9]*\).*/\1/p")
KMI="android${ANDV}-${KVER}"
log "[*] release=$REL kmi=$KMI"

# ---- panic 开关一律不碰（保持内核原值）
log "[*] panic knobs untouched (factory default)"

# ---- pick ksud ---------------------------------------------------------------
# Only the manager's own daemon library is ever executed as uid 0 in kernel
# domain.  SukiSU Nova randomizes its native library names (libksud.so ->
# lib<random>.so), so the file name alone is not a reliable selector: a
# candidate is used only after "<candidate> --version" reports ksud.
# Never fall back to "the biggest .so in the package": that could be an
# unrelated JNI library executed here as uid 0.
KSUD=""
KSUD_SRC=""
SRC="self"
KS_TMP=""

manager_lib_dirs() {
    for d in /data/app/*/"$MGR_PKG"*/lib/arm64-v8a \
             /data/app/*/"$MGR_PKG"*/lib/arm64 \
             /data/app/"$MGR_PKG"*/lib/arm64-v8a \
             /data/app/"$MGR_PKG"*/lib/arm64; do
        [ -d "$d" ] && echo "$d"
    done
}

probe_ksud() {
    _src=$1
    _tmp=/data/local/tmp/ksud.$$
    cp -f "$_src" "$_tmp" 2>/dev/null || { rm -f "$_tmp"; return 1; }
    chmod 755 "$_tmp" 2>/dev/null || { rm -f "$_tmp"; return 1; }
    _v=$("$_tmp" --version 2>/dev/null | head -1)
    case "$_v" in
        *[Kk][Ss][Uu][Dd]*|*KernelSU*|*SukiSU*)
            KSUD="$_tmp"; KSUD_SRC="$_src"; KS_TMP="$_tmp"; SRC="manager"
            log "[*] ksud source: $_src ($_v)"
            return 0 ;;
    esac
    log "[-] not ksud: $_src ($_v)"
    rm -f "$_tmp"
    return 1
}

# 1) canonical names first (KernelSU / SukiSU / APatch layouts)
for d in $(manager_lib_dirs); do
    for n in libksud.so libapd.so; do
        f="$d/$n"
        [ -f "$f" ] || continue
        probe_ksud "$f" && break 2
    done
done

# 2) renamed daemon (SukiSU Nova randomizer): random name, ksud content.
if [ -z "$KSUD" ]; then
    for d in $(manager_lib_dirs); do
        for f in "$d"/lib*.so; do
            [ -f "$f" ] || continue
            case "${f##*/}" in libksud.so|libapd.so) continue ;; esac
            # 小型 JNI 库也可能含 "late-load" 字符串（isLateLoadMode），
            # ksud 才同时具备内嵌模块资源名和 1 MB 以上的体积。
            _sz=$(stat -c %s "$f" 2>/dev/null || wc -c <"$f" 2>/dev/null || echo 0)
            [ "$_sz" -ge 1048576 ] 2>/dev/null || continue
            grep -aq 'late-load' "$f" 2>/dev/null || continue
            grep -aq '_kernelsu.ko' "$f" 2>/dev/null || continue
            probe_ksud "$f" && break 2
        done
    done
fi

if [ -z "$KSUD" ]; then
    for p in /data/adb/ksu/bin/ksud /data/adb/ksud /data/local/tmp/ksud /data/adb/apd; do
        [ -x "$p" ] && { KSUD="$p"; SRC="fallback"; break; }
    done
    log "[!] manager ksud not usable; fallback: ${KSUD:-none}"
fi
[ -z "$KSUD" ] && { log "[!] no ksud"; sync; exit 1; }
log "[*] ksud=$KSUD ($SRC) version=$("$KSUD" --version 2>/dev/null | head -1)"

# ---- signature enforcement off for the load (ExtractKit does this)
if [ -f "$SIGF" ]; then
    SIGV=$(cat "$SIGF" 2>/dev/null)
    [ "$SIGV" = "0" ] && SIGV=""
    [ -n "$SIGV" ] && echo 0 > "$SIGF" 2>/dev/null && log "[*] module_sig_enforce -> 0"
fi

# kptr_restrict=2 会把 /proc/kallsyms 的地址全部显示成 0，ksuinit 的符号重定位
# 会把未导出符号绑定到 0，模块随后加载失败。root 下先放开到 0；退出时恢复。
KPTR_OLD=$(cat /proc/sys/kernel/kptr_restrict 2>/dev/null)
DMESG_OLD=$(cat /proc/sys/kernel/dmesg_restrict 2>/dev/null)
if [ -n "$KPTR_OLD" ] && [ "$KPTR_OLD" != "0" ]; then
    if echo 0 > /proc/sys/kernel/kptr_restrict 2>/dev/null; then
        log "[*] kptr_restrict $KPTR_OLD -> 0"
    else
        log "[!] kptr_restrict=$KPTR_OLD，无法改为 0（kallsyms 可能全是 0）"
    fi
fi
if [ -n "$DMESG_OLD" ] && [ "$DMESG_OLD" != "0" ]; then
    echo 0 > /proc/sys/kernel/dmesg_restrict 2>/dev/null
fi
if [ -e /dev/kmsg ]; then
    chmod 666 /dev/kmsg 2>/dev/null && log "[*] /dev/kmsg -> 666"
fi
MD=$(cat /proc/sys/kernel/modules_disabled 2>/dev/null)
[ "$MD" = "1" ] && log "[!] modules_disabled=1：内核禁止加载模块，LKM 方案不可用"

if grep -q "^kernelsu " /proc/modules 2>/dev/null; then
    log "[*] kernelsu already loaded (package name is fixed at load time; reboot to change)"
else
    CAP_KMI=0; CAP_AS=0; CAP_PN=0
    H=$("$KSUD" late-load --help 2>&1)
    echo "$H" | grep -q -- "--kmi" && CAP_KMI=1
    echo "$H" | grep -q -- "--allow-shell" && CAP_AS=1
    echo "$H" | grep -q -- "--package-name" && CAP_PN=1
    log "[*] caps kmi=$CAP_KMI allow_shell=$CAP_AS package_name=$CAP_PN"
    # SukiSU Nova 的 late-load 会 double-fork：命令本身立刻返回 0，真正的
    # init_module 在孙进程里进行。必须等足够久，不能沿用官方 ksud 的 1.8s。
    wait_loaded() {
        i=0
        while [ $i -lt 40 ]; do
            grep -q "^kernelsu " /proc/modules 2>/dev/null && return 0
            [ -d /sys/module/kernelsu ] && return 0
            i=$((i+1)); sleep 0.5
        done
        # 模块被 SUSFS/隐藏逻辑从 /proc/modules 过滤时，用内核接口再确认一次。
        _kv=$("$KSUD" debug version 2>/dev/null | sed -n 's/^Kernel Version: //p')
        [ -n "$_kv" ] && [ "$_kv" != "0" ] && return 0
        return 1
    }
    try_load() {
        log "[*] late-load $*"
        "$KSUD" late-load "$@" >>"$OUT" 2>&1
        rc=$?
        if wait_loaded; then log "[+] loaded rc=$rc"; return 0; fi
        log "[-] not loaded after 20s rc=$rc"
        return 1
    }

    # 管理器自带的 ko 优先；SukiSU Nova 的 CI/manager-only 包可能只带部分 KMI
    # （r1 只有 android16-6.12 / android17-6.18），根本没有本机的 android15-6.6。
    # 这种情况下使用 App 内置的同证书 ko，再走同步 insmod。
    KO_ASSET="${KMI}_kernelsu.ko"
    KO_TMP=/data/local/tmp/ksud-ko.$$
    KO_FALLBACK="$(dirname "$OUT")/kernelsu.ko"
    MANAGER_KO=""
    BUNDLED=0
    rm -f "$KO_TMP"
    if "$KSUD" debug extract-binary "$KO_ASSET" "$KO_TMP" >>"$OUT" 2>&1; then
        MANAGER_KO="$KO_TMP"; EXTRACTED_KO="$KO_TMP"
        log "[*] manager embeds $KO_ASSET"
    else
        log "[!] manager 没有内嵌 $KO_ASSET"
        if [ "$KMI" = "android15-6.6" ] && [ -f "$KO_FALLBACK" ]; then
            MANAGER_KO="$KO_FALLBACK"; BUNDLED=1
            log "[*] 使用内置 $KO_ASSET（管理器证书哈希已匹配）"
        fi
    fi

    OK=0
    INSMOD_USED=0
    if [ -n "$MANAGER_KO" ] && [ "$BUNDLED" = 0 ]; then
        # VERIFIED ORDER (OnePlus 13 / 6.6.118 / ksud 3.3.1).
        # Plain "--allow-shell --package-name" is the one that works.  Passing --kmi
        # explicitly produced a malformed load state: the manager hung on its splash
        # screen and a later userspace reboot took the display HAL chain down.
        if [ $CAP_AS = 1 ] && [ $CAP_PN = 1 ]; then
            try_load --allow-shell --package-name "$MGR_PKG" && OK=1
        fi
        if [ $OK = 0 ] && [ $CAP_AS = 1 ]; then
            try_load --allow-shell && OK=1
        fi
    fi

    # 同步路径：insmod 不 daemonize，失败原因会直接落在日志里
    # （vermagic / signature / symbol / modules_disabled）。
    if [ $OK = 0 ] && [ -n "$MANAGER_KO" ]; then
        log "[*] insmod $MANAGER_KO"
        "$KSUD" insmod "$MANAGER_KO" allow_shell=1 >>"$OUT" 2>&1
        irc=$?
        log "[*] insmod rc=$irc"
        if wait_loaded; then OK=1; INSMOD_USED=1; log "[+] loaded by insmod"; fi
    fi

    if [ $OK = 1 ] && [ $INSMOD_USED = 1 ]; then
        log "[*] insmod ok, running late-load userspace setup"
        "$KSUD" late-load --allow-shell --package-name "$MGR_PKG" >>"$OUT" 2>&1
    fi

    if [ $OK = 0 ]; then
        log "[diag] modules_disabled=${MD:-?} kptr=$(cat /proc/sys/kernel/kptr_restrict 2>/dev/null) sig=$(cat "$SIGF" 2>/dev/null)"
        log "[diag] $(grep -E '^(Uid|CapEff):' /proc/self/status 2>/dev/null | tr '\n' ' ')"
        log "[diag] kallsyms_head=$(head -1 /proc/kallsyms 2>/dev/null)"
        log "[diag] kmsg=$(ls -l /dev/kmsg 2>&1)"
        {
            echo "--- logcat KernelSU ---"
            logcat -d -s KernelSU:* 2>/dev/null | tail -80
            echo "--- dmesg tail ---"
            dmesg 2>/dev/null | tail -40
        } >> "$OUT" 2>&1
    fi
    log "[*] ladder ok=$OK"
fi

# module_sig_enforce is restored by the EXIT trap (also on early failure).

# ---- 结束后清理驻留进程（固定行为，不做开关）
# Never kill this script or any of its ancestors (the tool process that
# spawned us): doing so makes tool exit 137 and the app reports a bogus
# failure for a successful handover.
_ancestors=" "   # 前后各留一个空格，供 case *" <pid> "* 匹配
_p=$$
while [ "$_p" -gt 1 ]; do
    _p=$(sed -n 's/^PPid:[[:space:]]*//p' /proc/$_p/status 2>/dev/null)
    [ -n "$_p" ] || break
    _ancestors="$_ancestors $_p"
done
_SELFDIR=$(cd "$(dirname "$0")" 2>/dev/null && pwd)
# 只清理"本次运行启动"的 holder：用 /proc/<pid>/stat 第 22 列（starttime，单位 jiffies）
# 与本 shell 的 starttime 比较。历史上 abort_armed_and_park 留下的 PARKED holder 仍在
# 内核侧占着被引用的槽位，杀它等于踩悬空指针；此前仅靠 rm -f 让 exe 变 "(deleted)" 才没命中，
# 属于未声明的副作用，这里改为显式判定。
_self_start=$(awk '{print $22}' /proc/$$/stat 2>/dev/null)
log "[*] self_start=$_self_start（本次运行 holder 判定基线）"
# 判据不可用时必须 fail-safe：self_start 为空会让下面的"跳过历史 holder"恒假，
# 于是连上一次 abort 留下的 PARKED holder 也会被 kill（踩悬空指针 -> panic）。
if [ -z "$_self_start" ]; then
    log "[!] self_start 读取失败：保留全部 holder，不杀（重启后回收）"
    _h=""
    _skip_all=1
fi
# 杀 holder 之前必须确认 outq 已经 disarm：holder 持有 anchor/pad fd，outq[0] 若仍指向
# 内核对象，关闭 fd 会让 uhid_char_release() 对它 kfree()（实测导致 panic）。
# tool 在 disarm 成功时打印 "[+] outq disarmed"；没有这行说明 disarm 没跑到或失败了，
# 此时 holder 必须留着占住槽位，等重启回收。
_disarmed=0
# 判据不能用 tool.log：plog() 以 O_APPEND 打开且从不截断，上一个 boot 成功运行
# 留下的 "outq disarmed" 会永久留在文件里，于是任何"exec 了 shell 但没走到
# disarm"的路径都会被历史记录放行。改用每次运行唯一的标记文件：tool 在启动时
# 删除它，只有 disarm 真正成功才重新写出来。
_DISARM_MARK="$(dirname "$OUT")/DISARMED"
if [ -f "$_DISARM_MARK" ]; then
    _disarmed=1
fi
if [ "$_disarmed" != 1 ] || [ -n "$_skip_all" ]; then
    log "[!] 不杀 holder（disarmed=$_disarmed self_start=$_self_start）：重启后回收"
    log "[*] holders now: $(pidof tool 2>/dev/null)"
else
    _h=""
    for _q in $(pidof tool 2>/dev/null); do
        [ "$(readlink /proc/$_q/exe 2>/dev/null)" = "$_SELFDIR/tool" ] || continue
        _q_start=$(awk '{print $22}' /proc/$_q/stat 2>/dev/null)
        if [ -n "$_self_start" ] && [ -n "$_q_start" ] && [ "$_q_start" -lt "$_self_start" ]; then
            log "[!] 跳过历史 holder $_q（非本次运行启动，不杀）"
            continue
        fi
        _h="$_h $_q"
    done
    for _p in $_h; do
        case " $_ancestors " in
            *" $_p "*) continue ;;
        esac
        kill -9 "$_p" 2>/dev/null && log "[*] killed holder $_p"
    done
    log "[*] holders now: $(pidof tool 2>/dev/null)"
fi

log "[+] modules=$(grep -c "^kernelsu " /proc/modules 2>/dev/null) enforce=$(getenforce 2>/dev/null) panic_on_oops=$(cat /proc/sys/kernel/panic_on_oops 2>/dev/null)"
SU_BIN=""
for _s in /system/bin/su /data/adb/ksu/bin/su; do
    [ -e "$_s" ] && { SU_BIN="$_s"; break; }
done
if [ -z "$SU_BIN" ]; then
    log "[*] su 尚未生成：App 会自动拉起 root 管理器，等它装好 su 后再执行后续步骤。"
    log "    （手动跑本脚本时才需要自己打开一次管理器）"
fi
log "[+] su=$(ls -l "$SU_BIN" 2>/dev/null | head -1)"
sync

# ---- 修复被 root 进程创建/改写而落成 unlabeled 的 App 数据文件 ----
# 当 selinux_state.initialized=0（策略被视为未加载）时，以 root 创建的文件拿不到 SID，
# 会落成 u:object_r:unlabeled:s0，重启也不恢复（label 持久化在磁盘上）。
# 一加12 上曾因此让 contacts2.db-shm/-wal 变 unlabeled，导致拨号与骚扰拦截闪退。
for _p in /data/data/com.android.providers.contacts /data/data/com.android.providers.telephony; do
    [ -d "$_p" ] || continue
    if restorecon -R "$_p" 2>/dev/null; then log "[*] restorecon: $_p"; fi
done
