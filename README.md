[English](README.en.md)

# uhidroot

基于 CVE-2026-99491 和 CVE-2026-98499，面向欧加真设备的免解锁 Bootloader 临时 root 实现，成功率95%以上，快速路径命中时耗时约3s。

## 本项目包含什么

| 模块 | 内容 |
|---|---|
| 标定引擎 | 从 boot.img 解出内核 → 还原 kallsyms（自研定位算法）→ 解析 BTF → 生成 104 键配置档；全程离线、无需 PC |
| 执行后端 | 命令拼装、参数注入、late-load 交接、guard 卸载、退出码语义（0 / 4 / 其它） |
| 利用链集成 | 集成 CVE-2026-99491 原生载荷（tool），负责偏移注入、进程编排与失败清理 |
| 设备与配置管理 | 内置 23 个内核 build 配置档、按 `uname -r` 选档、导入/导出/改名/删除、解析 OTA 与 boot.img |
| 界面 | Jetpack Compose（基于 YuKongA/ghostlock-app 的界面与架构），Shizuku 通道与执行日志 |

## 漏洞

| 编号 | 位置 | 用途 |
|---|---|---|
| **CVE-2026-99491** | `/dev/uhid` wacom 兄弟 `input_dev` 释放后使用 | 内核任意写 / 提权 |
| **CVE-2026-98499** | ToolSerial 越界读 | 泄露内核基址（KASLR） |

触发方式：向 `/dev/uhid` 注册一个 wacom 风格的 HID 设备，其 sibling `input_dev`
与 `uhid_device` 生命周期不一致；在释放后通过残留指针写入伪造的 `cred`，
再用 `real_cred` 模式保持 `cred == real_cred`，避免内核后续校验不一致。

利用链与原生载荷来自 [woshigenm/CVE-2026-99491](https://github.com/woshigenm/CVE-2026-99491)
（5.15 参考实现）；界面与架构基于 [YuKongA/ghostlock-app](https://github.com/YuKongA/ghostlock-app)（Apache-2.0）。
设备端标定、配置档生成、执行后端与 guard 处理为本项目自有实现。

## 链路

```
1  准备      Shizuku 取得 shell 权限，把 tool / profile.json 推入 /data/local/tmp
2  KASLR      ToolSerial 越界读泄露内核基址
3  UAF        uhid + wacom 释放兄弟 input_dev，重占该槽位
4  写原语    伪造 cred（init_cred 模板），cred == real_cred
5  提权      执行 late-load.sh（uid 0）
6  guard     卸载 oplus_secure_guard_new（已上锁设备必须，见下）
7  KSU       定位 ksud（兼容 SukiSU Nova 随机化库名）→ late-load → su 就绪 → 拉起管理器
```

## 设备与内核

内置 **23 个内核 build** 的配置档，覆盖 13 个机型（一加 / OPPO / realme，SM8750 家族）。
运行期按 `uname -r` 精确选档；未命中则拒绝执行，并提示先解析一次 `boot.img`。

| 机型 | 代号 | 内核 build |
|---|---|---|
| 一加 13 | `PJZ110` | 11 |
| 一加 13T | `PKX110` | 10 |
| 一加 Ace 5 Pro | `PKR110` | 7 |
| OPPO Find X8 Ultra | `PKJ110` | 8 |
| OPPO Find N5 / 卫星版 | `PKH110` / `PKH120` | 7 / 6 |
| OPPO Pad 4 Pro / 一加 Pad 2 Pro | `OPD2409` / `OPD2413` / `OPD2415` | 6 / 8 / 3 |
| realme GT7 Pro / 竞速版 | `RMX5010` / `RMX5090` | 7 / 6 |

后续会继续登记其它 SoC（8 Elite Gen 5 / 8 Elite Gen 5 等）的 build。
完整列表（含每个系统版本）见 [docs/supported-devices.md](docs/supported-devices.md)。

## 防止 ksud 被杀

`oplus_secure_guard_new` 由 bootargs 里的 `verified_bootstate` 决定是否生效：

- **已解锁**（`orange`）：模块加载后不做任何事
- **已上锁**（`green`）：在提权瞬间触发 `root_check` 并向 userspace 发 kevent，
  且会拦截 `/data/adb/ksud` 的 `execve`

所以 `late-load.sh` 拿到 root 后**第一件事**就是 `rmmod` 该模块（实测暴露窗口 60 ms）。
若卸载失败，App 会输出 `[warn]` 并以退出码 4 结束，而不是假装完成。

## 管理器支持

- 官方 KernelSU / SukiSU Ultra：直接使用管理器 APK 内的 `libksud.so`
- SukiSU Nova（`com.sukisu.nova`）：native 库名会被随机化（如 `liblaapkjdiji.so`），
  App 与 `late-load.sh` 改为按内容（`late-load` + 内嵌 `_kernelsu.ko`）识别，
  并用 `--version` 确认确实是 ksud 后才以 uid 0 执行
- “自动”按内置优先级选择已安装的管理器；只装 SukiSU Nova、没装官方 KernelSU 时也能选对
- SukiSU Nova 的 CI/manager-only 包可能只带部分 KMI 的 ko（例如 r1 只有 android16-6.12、
  android17-6.18）。App 内置了 `android15-6.6_kernelsu.ko`（取自官方 v3.0.0，证书哈希与 r1
  相同），管理器缺这个 KMI 时自动用内置 ko 走 `ksud insmod`
  （`app/src/main/assets/kernelsu.ko`，sha256 `aa1554a6e67393d0f20308fe26867b7187839b26150b376588ada7438dc47ebd`）

### 1.5.1 的交接诊断

- SukiSU Nova 的 `late-load` 会 double-fork：命令本身立刻返回 0，真正的 `init_module` 在孙进程里，
  因此等待时间从 1.8s 提高到 20s
- root 下先把 `kptr_restrict` 放开到 0（结束后恢复），避免 `/proc/kallsyms` 地址全为 0 导致符号绑定失败
- `late-load` 失败时把内嵌 `*_kernelsu.ko` 提出来，用 `ksud insmod` 同步加载，失败原因会直接写进
  `late-load.txt`，同时附上 `logcat -s KernelSU` 与 `dmesg` 末尾

## 构建

| 项 | 版本 |
|---|---|
| Gradle | 9.7.1（wrapper） |
| Gradle daemon JVM | 25（`gradle/gradle-daemon-jvm.properties`） |
| Kotlin/Java 编译工具链 | 21（`jvmToolchain(21)`） |
| compileSdk | 37.2 / minSdk 31 / targetSdk 37 |

构建前需要 `local.properties`（`sdk.dir=…`）或环境变量 `ANDROID_HOME` 指向 Android SDK。

```bash
./gradlew testDebugUnitTest     # 87 个用例
./gradlew assembleDebug         # 调试包（固定使用调试证书）
```

发布包必须提供签名密钥，缺省会直接失败（不会回落到调试证书）：

```bash
KEYSTORE_PATH=release.jks KEYSTORE_PASS=*** KEY_ALIAS=*** KEY_PASSWORD=*** \
  ./gradlew assembleRelease
```

`versionCode` 固定在仓库（当前 65），可用 `-PverCode=N` 覆盖；不依赖 git 提交数，
浅克隆与完整克隆得到的版本号一致。

## 目录

```
app/src/main/kotlin/com/uhidroot/app/
├── backend/   命令拼装、late-load 交接、配置档存储、标定运行
├── calib/     boot.img 解析、BTF / kallsyms 还原、配置档生成
├── data/      仓库实现、管理器扫描、OTA 分区读取
├── domain/    模型与用例（含纯函数闸门 ReleaseGate）
├── shizuku/   Shizuku 执行通道
└── ui/        Compose 界面与 ViewModel
```

仓库内含两个预编译产物（`app/src/main/assets/tool`、`app/src/main/jniLibs/arm64-v8a/libzstd-jni-*.so`），
便于直接构建；前者已去除调试段中的本机构建路径。

## 风险

内核侧操作可能导致重启、数据丢失或设备不可用。仅用于自有设备的调试与恢复，
风险自负；请确认当地法律与厂商条款。

## 许可

GPL-2.0，见 [LICENSE](LICENSE)。与上游 CVE-2026-99491 的 GPL-2.0-only 保持一致。
