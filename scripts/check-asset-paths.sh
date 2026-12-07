#!/bin/sh
# 校验内置二进制里不含构建机路径。在仓库根（含 app/src/main/assets/tool）执行。
# 发布物里不许出现构建机绝对路径（docs/release-process.md §2）。
# 设备侧路径（/data/local/tmp/...）是合法的，不在此列。
set -e
targets="${*:-app/src/main/assets/tool}"
PAT='^(/home/|/Users/|/root/|/opt/|/mnt/|/workspace/|/build/)'
bad=0
for f in $targets; do
    if [ ! -f "$f" ]; then
        echo "FAIL: 找不到 $f（在仓库根执行，或显式传路径）"
        bad=1
        continue
    fi
    n=$(strings "$f" 2>/dev/null | grep -cE "$PAT" || true)
    if [ "$n" != "0" ]; then
        echo "FAIL: $f 含 $n 条构建机绝对路径"
        strings "$f" | grep -E "$PAT" | head -5
        bad=1
    else
        echo "ok: $f"
    fi
done
exit $bad
