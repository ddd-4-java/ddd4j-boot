#!/usr/bin/env bash
# 只验收本地发布候选。每项保留独立结果，不执行安装、签名、推送或部署。
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
export DDD4J_REPORT_DIR="${DDD4J_REPORT_DIR:-$PWD/target/release-quality}"
export PYTHONDONTWRITEBYTECODE=1
failures=()
# 仅在执行仓库的 CVE 检查时传入扫描凭据。
nvd_key=${NVD_API_KEY:-}
unset NVD_API_KEY
check() {
  local name=$1
  shift
  if "$@"; then
    echo "[PASS] $name"
  else
    echo "[FAIL] $name" >&2
    failures+=("$name")
  fi
}

# 工作树不洁时停止，防止在非候选内容上执行 clean。
DDD4J_REQUIRE_CLEAN_WORKTREE=true bash scripts/verify-release-worktree.sh
check reactor python3 scripts/consistency/verify_reactor.py
check records python3 scripts/check_no_records.py
check regression python3 -m unittest discover -s scripts -p 'test_*.py'
check build ./mvnw -B -ntp -fae clean verify
check release-model ./mvnw -B -ntp -fae -Prelease validate
check convergence ./mvnw -B -ntp -fae org.apache.maven.plugins:maven-enforcer-plugin:3.6.3:enforce@dependency-convergence -Denforcer.rules=dependencyConvergence
sbom="$DDD4J_REPORT_DIR/sbom/ddd4j-sbom.json"
sbom_ok=false
if bash scripts/generate-sbom.sh --full-reactor && [[ -s "$sbom" ]]; then
  sbom_ok=true
  check spring python3 scripts/verify_spring_release.py --sbom "$sbom"
else
  failures+=("sbom" "spring-input")
fi
if bash scripts/generate-license-report.sh; then
  if [[ "$sbom_ok" == true ]]; then
    check licenses bash scripts/verify-license-policy.sh
  else
    failures+=("license-sbom-input")
  fi
else
  failures+=("license-inventory")
fi
NVD_API_KEY="$nvd_key" DDD4J_ENABLE_CVE_SCAN=true check cve bash scripts/scan-cve.sh
unset nvd_key
check worktree env DDD4J_REQUIRE_CLEAN_WORKTREE=true bash scripts/verify-release-worktree.sh
if (( ${#failures[@]} )); then
  echo "[FAIL] ${failures[*]}" >&2
  exit 1
fi
echo "[PASS] Local release checks completed"
