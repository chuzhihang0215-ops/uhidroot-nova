# OTA payload 解码（XZ / LZMA2）

`XzDecoder` 是纯 Kotlin 实现，直接解 update_engine payload 里的 op 数据。

## 支持的过滤器链

| 链 | 说明 |
|---|---|
| `LZMA2` | 6.6 / 6.1 / 6.12 的大多数包 |
| `ARM64 BCJ + LZMA2` | 部分 6.18（如 PYB110）与后续内核镜像 |

其余过滤器（x86/ARM/Delta 等）仍然报 `unsupported filter`。

## 两个已修的解码缺陷

1. **ARM64 BCJ 反变换**（本版新增）：BL 立即数是字节偏移（解码时减 `pos`），
   ADRP 是 21 位页偏移（减 `pos >> 12`），且**只在 ±512 MiB 内转换**，
   必须用同样的门限，否则会改坏未转换的指令。
2. **非压缩块不能重置 LZMA 状态**：xz 生成的流在非压缩块（control `0x01/0x02`）之后，
   会以 `reset=0` 的 LZMA 块继续；早先的实现把 `lzma` 置空，解码立刻错位，
   表现为 `match distance beyond decoded data`（PYB110 三个包就是栽在这里）。

## 验证方式

- 单测夹具：真实内核段 256 KiB，`xz --format=xz --arm64 --lzma2=preset=9` 压缩，
  `src/test/resources/bcj/arm64_sample.xz`（另附不带 BCJ 的 `plain_sample.xz`），
  以原数据 sha256 作为期望值。
- 端到端：PYB110_17.0.0.152 的 boot 分区 21 个 XZ op 全部与 `xz -dc` 逐字节一致（21/21）。