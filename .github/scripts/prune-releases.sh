#!/usr/bin/env bash
set -euo pipefail

# 清理过期的 GitHub Release：删除发布时间超过 TTL 的版本，始终保留最新一个。
# 环境变量：GH_TOKEN、REPO（owner/repo）、TTL_DAYS（默认 3）、DRY_RUN（false/true）
# 只删除 Release 与其中的附件，不动 git tag。

repo="${REPO:?REPO is required}"
ttl_days="${TTL_DAYS:-3}"
dry_run="${DRY_RUN:-false}"

now=$(date -u +%s)
cutoff=$(( now - ttl_days * 86400 ))
echo "TTL=${ttl_days}d  now=$(date -u -d "@${now}" +%Y-%m-%dT%H:%M:%SZ)  cutoff=$(date -u -d "@${cutoff}" +%Y-%m-%dT%H:%M:%SZ)"

# 按发布时间倒序：第一条为最新，永远跳过。
mapfile -t rows < <(gh release list -R "$repo" --limit 200 \
  --json tagName,publishedAt,createdAt \
  --jq 'sort_by(.publishedAt // .createdAt) | reverse | .[] | "\(.tagName)\t\(.publishedAt // .createdAt)"')

if [ "${#rows[@]}" -eq 0 ]; then
  echo "没有 Release，结束"
  exit 0
fi

keep="${rows[0]%%$'\t'*}"
echo "保留最新 Release：$keep"

removed=0
for row in "${rows[@]:1}"; do
  tag="${row%%$'\t'*}"
  ts="${row##*$'\t'}"
  if [ -z "$ts" ] || [ "$ts" = "null" ]; then
    echo "跳过 $tag：缺少发布时间"
    continue
  fi
  published=$(date -u -d "$ts" +%s)
  age_days=$(( (now - published) / 86400 ))
  if [ "$published" -ge "$cutoff" ]; then
    echo "保留 $tag：${age_days} 天，未过期"
    continue
  fi
  if [ "$dry_run" = "true" ]; then
    echo "[dry-run] 将删除 $tag（${age_days} 天）"
    continue
  fi
  echo "删除 $tag（${age_days} 天，已超过 ${ttl_days} 天）"
  gh release delete "$tag" -R "$repo" --yes
  removed=$((removed + 1))
done

echo "完成：删除 ${removed} 个 Release，保留最新 ${keep} 与 ${ttl_days} 天内的版本"
