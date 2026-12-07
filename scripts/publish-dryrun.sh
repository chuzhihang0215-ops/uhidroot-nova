#!/bin/bash
# 发布预演：把"公开仓会收到的那棵树"在完全隔离的目录里重建一遍并验证。
#
# 与 sync-public.sh 的区别：这里从零 git init 一个**没有任何 remote** 的仓库，
# 因此物理上不可能推送；sync-public.sh 则在真实公开仓上操作（默认 DRY，需 PUSH=1）。
#
# 用法：scripts/publish-dryrun.sh [目标目录]（默认 /tmp/uhidroot-publish-dryrun）
set -eo pipefail
SRC="$(cd "$(dirname "$0")/.." && pwd)"
DST="${1:-/tmp/uhidroot-publish-dryrun}"
EXCLUDE=(
  '^docs/archive/'
  '^docs/release-process.md$'
  '^LICENSE$'
  '^README.md$'
  '^app/src/main/jniLibs/'
)
rm -rf "$DST"; mkdir -p "$DST"
cd "$SRC"
files=$(git ls-files)
for pat in "${EXCLUDE[@]}"; do files=$(printf "%s\n" "$files" | grep -vE "$pat" || true); done
printf "%s\n" "$files" | while read -r f; do
  [ -n "$f" ] || continue
  mkdir -p "$DST/$(dirname "$f")"
  cp -p "$f" "$DST/$f"
done
mkdir -p "$DST/app/src/main/jniLibs/arm64-v8a"
cp -p "$SRC/app/src/main/jniLibs/arm64-v8a/"*.so "$DST/app/src/main/jniLibs/arm64-v8a/"

cd "$DST"
git init -q .
git add -A
echo "[dryrun] 文件数: $(git ls-files | wc -l)"
echo "[dryrun] remote 数: $(git remote | wc -l)（必须为 0）"
[ "$(git remote | wc -l)" = "0" ] || { echo "FAIL: 隔离仓竟然有 remote"; exit 1; }
if [ -n "$(git status --porcelain -uall | head -1)" ]; then
  git -c user.name=dry -c user.email=dry@local commit -q -m "dryrun snapshot"
fi
sh scripts/check-asset-paths.sh
: "${ANDROID_HOME:?需要设置 ANDROID_HOME（local.properties 不入库）}"
echo "[dryrun] 构建（ANDROID_HOME=$ANDROID_HOME）:"
# 预演只验证"公开树能在干净目录里编译通过"：release 需要签名密钥（不入库、不给脚本），
# 因此这里用 assembleDebug；正式签名由真实仓库的发布流程负责。
if ./gradlew --offline --no-daemon --console=plain assembleDebug 2>&1 | grep -E "BUILD (SUCCESSFUL|FAILED)"; then
  :
else
  echo "[dryrun] FAIL: 公开树无法在干净目录构建"; exit 1
fi
echo "[dryrun] OK: 公开树可独立构建，且无 remote"
