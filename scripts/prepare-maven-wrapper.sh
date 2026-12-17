#!/usr/bin/env bash
# 只重试 Wrapper 获取 Maven 时的临时网络故障，构建与测试仍单次执行。
set -euo pipefail

log=$(mktemp)
trap 'rm -f "$log"' EXIT
for delay in 10 30 60 0; do
  if ./mvnw --version >"$log" 2>&1; then
    cat "$log"
    exit 0
  else
    status=$?
  fi
  cat "$log" >&2
  if [[ "$delay" == 0 ]] || ! grep -Eq 'HTTP (response code: )?(429|5[0-9]{2})\b|SocketTimeoutException|Connection reset|Read timed out' "$log"; then
    exit "$status"
  fi
  echo "Maven Wrapper 下载遇到临时网络错误，等待 ${delay} 秒后重试。" >&2
  sleep "$delay"
done
