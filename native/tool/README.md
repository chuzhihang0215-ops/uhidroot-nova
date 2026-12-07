# uhidroot native payload (tool)

本目录是 App 内置可执行文件 `app/src/main/assets/tool` 的**完整源码**。
APK 分发的二进制与本目录源码一一对应（GPL-2.0，见仓库根 LICENSE）。

## 构建

```sh
make tool NDK=/path/to/android-ndk
cp build/tool ../../app/src/main/assets/tool
```

产物为 aarch64 静态二进制，bionic libc。

## 说明

- 源码曾长期只存在于研究目录（未纳入版本库），2026-12 起纳入本仓库；
- `-g` 已移除并加了 `-ffile-prefix-map` / `-fmacro-prefix-map`，保证二进制里
  不出现构建机路径（发布检查脚本会验证这一点）；
- 交叉校验：从本目录重新构建的二进制应与 `assets/tool` 逐字节相同。
