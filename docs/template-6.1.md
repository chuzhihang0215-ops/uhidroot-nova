# 6.1（8 Gen 3 / SM8650）模板标定报告

## 结论

`assets/templates/6.1.json` 对 **8 个机型代号 / 185 个 boot.img 全部 ok=true**（0 失败）。

## 模板怎么来的（不是猜的）

用 6 个样本（每 6.1 minor 一个）做差分，确定哪些键随 build 变、哪些不随：

| 样本 | release |
|---|---|
| RMX3888_14.0.0.237 | 6.1.25 |
| RMX3800_14.0.0.181 | 6.1.57 |
| PKG110_15.0.0.801 | 6.1.75 |
| PJD110_15.0.0.860 | 6.1.118 |
| PKG110_16.0.5.701 | 6.1.141 |
| PJX110_16.0.5.1301 | 6.1.157 |

**随 build 变（11 个键，必须派生，不能进模板）**：`release`、`label`、`cred_site_low21`、`sym_uhid_worker`、`sym_ihe_default`、`sym_inject_event`、`sym_init_cred`、`sym_per_cpu_offset`、`sym_runqueues`、`sym_selinux_state`、`sym_input_dev_list`。

**不随 build 变（94 个键）**：其中 `ts_off_*`、`cred_*`、`input_dev_*`、`input_handle_*`、`rq_off_*` 由 BTF 派生；payload 几何（`c_off_*`）与 `spray_*` 是**用户态缓冲布局**，与内核无关，直接沿用即可。

## 相对 6.6 模板改了什么

| 键 | 6.6 模板 | 6.1 模板 | 依据 |
|---|---|---|---|
| `cred_req` | 184 | **176** | 上游 `CRED_REQ 0xb0`；本内核 BTF `sizeof(cred)=176` 一致 |
| `spray_len` | 1584 | **1584**（曾错写为 1664）| UDP 喷射必须同时满足两条：① `spray_len + 48 ≥ input_dev_size`（1608）② skb 数据区 `align64(len+32) + 384 ≤ 2048` 才能落 kmalloc-2k。1664 让数据区达 2112 字节 → 全落 kmalloc-4k，reclaim 永远 miss（PJX110 实测 `own2k=0 own4k=65`）。可行窗口 1560..1632，取 1584 |
| `selinux_initialized_off` | 1 | **2** | 6.1 的 `selinux_state` 有 `checkreqprot`(1)，`initialized` 落在 2；模板值 1 在 6.1 上指向 checkreqprot |
| `selinux_enforcing_off` | 0 | 0 | 6.1 与 6.6 一致 |
| `c_off_h/p/d/e/scratch/fake` | 512/640/768/2400/2560/3002 | **保持不变** | 这是 payload 内布局，不随内核变；上游 5.15 的 512/584/642/762/1200/2048 与我方校验规则冲突（region overlap），不采用 |

## 还留着两个已知项（不阻断出档，但运行期要留意）

1. ~~`kcfi_handle_events` / `kcfi_handler_event`：6.1 的原型哈希与 6.6 不同~~ —— **已核实为误判**：
   KCFI typeid 是**函数原型**的哈希，不是内核构建的哈希，原型不变则跨版本稳定。
   实测 107 份 6.1 内置档与 23 份 6.6 内置档用的是同一对值（3915957743 / 4149655939），
   因此沿用模板值是正确的，已写入 `KERNEL_INDEPENDENT` 白名单。
2. `input_handle_events_off`：6.1 的 BTF 没有 `input_handle.events/handle_events` 成员，保持 0。tool 会按 `h + IH_EVENTS_OFF` 写函数指针，需要真机确认该路径是否被走到。

## 为什么之前那台 Pad 3 Pro 会 panic

它用的是 6.6 兜底模板：`sym_ihe_default` 保留 6.6 的绝对地址（本内核符号在 `0xffffffc008xxxxxx`）、`cred` 偏移按 184 算（6.1 是 176）、`spray_len` 1584 < `input_dev` 1608、`selinux_initialized_off` 指向 checkreqprot —— 任一项都足以让内核按野指针写 → panic → 自动重启，5 次全中。
---

## 勘误（2026-12）

- **本模板曾经是 6.6 的克隆**：只把 `cred_bytes` 改成 176，`ts_off_cred`(2080)、
  `ts_off_real_cred`(2072)、`ts_off_comm`(2096)、`cred_uid_off`(8)、`cred_security_off`(128)、
  `cred_cap_permitted_off`(56) 等 **31 个键仍是 6.6 的值**。现已用 6.1.118 的真机实测档
  重生成，并用第三方真机偏移表交叉核对（`task_cred` 2104 / `task_real_cred` 2096 / `task_comm` 2120）。
- **`input_dev_size` 就是 1608**（6.6 是 1632）；我在 2026-12 的一次"勘误"里曾错写成 1632，现回正 —— 107 份 6.1 内置档与模板全部是 1608。
- **KCFI 两个哈希与 6.6 相同**，原因是它们哈希的是函数原型而非内核构建。
- 以上均由 `TemplateMatchesProfilesTest` 锁定，模板再被覆盖成 6.6 的值会导致测试失败。

## 勘误：spray_len 1664 是错的（2026-12-04，PJX110 6.1.118 实测）

6.1 档的 `spray_len` 曾被改成 **1664**，理由只验了「payload + 48 ≥ input_dev_size」。
但 UDP spray 的 skb 数据区尺寸是：

    SKB_DATA_ALIGN(spray_len + 4 ipopt + 8 udp + 20 ip) + SKB_DATA_ALIGN(sizeof(skb_shared_info))

6.1/6.6 arm64 的 `sizeof(skb_shared_info)` = **384**（由实测边界反解：6.6 的 1584 落 2k、
6.1 的 1664 落 4k）。于是：

| spray_len | align64(len+32) | + 384 | cache | 结果 |
|---|---|---|---|---|
| 1584 | 1664 | **2048** | kmalloc-2k | ✓ |
| 1664 | 1728 | **2112** | kmalloc-4k | ✗ |

**现场证据**（PJX110 / 6.1.118，诊断包实测）：

    freescan found=2 hit=0 samepage=2 own=196 own2k=0 own4k=65

`own2k=0` —— spray 一个都没落进 kmalloc-2k；`own4k=65` —— 全落 4k。
被释放的 `input_dev`（kmalloc-2k）永远填不上 → `hit=0` → `bootstrap fire failed`。

6.6 上同一行是 `own2k=64 own4k=1`，所以 6.6 从未暴露这个问题。

**修法**：6.1 的 `spray_len` 改回 **1584**（108 个档 + 模板），并把约束 ② 加进
`WacomCalib.validate()` —— 现在 `spray_len=1664` 会被直接判不合格：

    ! spray_len 1664 puts the skb data area at 2112 bytes (kmalloc-4k); the reclaim
      needs kmalloc-2k, so it can never hit the freed input_dev slot
      (max spray_len for kmalloc-2k is 1632)

**注意**：这条约束对所有家族都适用。6.1 的可行窗口是 1560..1632，6.6 是 1584..1632。
