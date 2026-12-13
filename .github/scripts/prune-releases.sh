#!/usr/bin/env bash
set -euo pipefail

# 清理 GitHub Release：只保留最近 KEEP_COUNT 个，其余连同附件一起删除。
# 环境变量：GH_TOKEN、REPO（owner/repo）、KEEP_COUNT（默认 3）、DRY_RUN（false/true）
# 只删除 Release 与其中的附件，不动 git tag。

repo="${REPO:?REPO is required}"
keep_count="${KEEP_COUNT:-3}"
dry_run="${DRY_RUN:-false}"

if ! [[ "$keep_count" =~ ^[0-9]+$ ]] || [ "$keep_count" -lt 1 ]; then
  echo "::error::KEEP_COUNT must be a positive integer, got: $keep_count"
  exit 1
fi

# 按发布时间倒序：前 keep_count 条保留。
mapfile -t rows < <(gh release list -R "$repo" --limit 200 \
  --json tagName,publishedAt,createdAt \
  --jq 'sort_by(.publishedAt // .createdAt) | reverse | .[] | "\(.tagName)\t\(.publishedAt // .createdAt)"')

total="${#rows[@]}"
if [ "$total" -eq 0 ]; then
  echo "没有 Release，结束"
  exit 0
fi

echo "共 ${total} 个 Release，保留最近 ${keep_count} 个"

removed=0
index=0
for row in "${rows[@]}"; do
  tag="${row%%$'\t'*}"
  ts="${row##*$'\t'}"
  if [ "$index" -lt "$keep_count" ]; then
    echo "保留 $tag（第 $((index + 1)) / ${keep_count} 个）$ts"
    index=$((index + 1))
    continue
  fi
  if [ "$dry_run" = "true" ]; then
    echo "[dry-run] 将删除 $tag（$ts）"
  else
    echo "删除 $tag（$ts）"
    gh release delete "$tag" -R "$repo" --yes
    removed=$((removed + 1))
  fi
  index=$((index + 1))
done

echo "完成：删除 ${removed} 个 Release，保留最近 ${keep_count} 个"
