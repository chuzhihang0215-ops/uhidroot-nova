# 标定模板与内核家族

模板按**内核家族**（`major.minor`）选择：`assets/templates/<family>.json`。
解析镜像时命中同 build 内置档（L0）优先用内置档，否则退到家族模板（L1）；
**没有独立模板的家族不会退回 6.6，而是直接拒绝**（见下）。

## 现有模板

| 家族 | 模板 | 内置档 | 说明 |
|---|---|---|---|
| 6.6（8 Elite / SM8750） | `templates/6.6.json` | 23 份 | 基准；一加 13（PJZ110）真机跑通 |
| 6.1（8 Gen 3 / SM8650） | `templates/6.1.json` | 107 份 | `cred_req` 176、`spray_len` 1664、`selinux_initialized_off` 2 |

6.12 / 6.18 的模板**已删除**：它们此前与 `6.6.json` 逐字节相同（105 个键全等），
选中等于是拿 6.6 的偏移去跑新内核。这两个家族目前没有独立模板，`KernelFamily.templateAsset()`
返回 null，调用方必须拒绝而不是静默兜底。要支持它们，需要按家族独立标定后重新入库。

## 三条硬性规则（缺一不可）

1. **家族断言**：`kver < 6.4 ⇔ selinux_initialized_off == 2`（v6.4 移除 `checkreqprot`，
   `initialized` 从 +2 前移到 +1）。不满足直接判为问题档。
2. **内核相关键必须派生**：标定结束时，模板里凡未被本内核派生、又不在
   `WacomCalib.KERNEL_INDEPENDENT` 白名单里的键，一律**硬失败**并列出键名。
3. **模板与实测档一致**：每个模板与同家族全部内置档在 23 个结构体键上必须完全一致
   （`TemplateMatchesProfilesTest` 锁定）。

这些规则来自一次真实事故：`templates/6.1.json` 曾是从 6.6 复制的，只把 `cred_bytes`
改成 176，而 `ts_off_cred`(2080→应 2104)、`cred_uid_off`(8→应 4)、`cred_security_off`(128→应 120)
等 31 个键仍是 6.6 的值 —— 任何退回模板的 6.1 设备都会拿错 24 字节的偏移去写 cred。

## 执行闸门

`KernelFamily.VALIDATED` 目前只有 `6.6`：

- 6.1 能出档且已在真机上验证过"不再崩溃"，但**利用链的端到端（含 tracefs 就地改 cred）**
  尚待真机确认，因此仍默认拒绝执行（退出码 5）；
- 主界面有「允许在未验证内核上执行（测试用）」开关，打开后继续并在日志标注高风险；
- 真机验证通过后把家族加进 `VALIDATED` 即可放开。

## 6.1 模板的来历

见 `docs/template-6.1.md`。2026-12 追加：模板改为**直接用 6.1.118 的真机实测档重生成**，
并用第三方真机偏移表交叉核对（`task_cred` 2104 / `task_real_cred` 2096），与 107 份内置档一致。
