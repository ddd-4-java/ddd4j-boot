#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CVE_DIR="${DDD4J_REPORT_DIR:-${ROOT_DIR}/target/release-quality}/cve"
cd "${ROOT_DIR}"
if [[ "${DDD4J_ENABLE_CVE_SCAN:-false}" != "true" ]]; then
  echo "[SKIP] CVE scan is disabled"
  exit 0
fi
if [[ -z "${NVD_API_KEY:-}" ]]; then
  echo "[FAIL] NVD_API_KEY is required" >&2
  exit 1
fi
# Dependency-Check 13.1.0 要求 Java 11 以上。仅扫描子进程切换 JDK，编译与测试仍使用各维护线的 JDK。
java_major() {
  local banner pattern='(openjdk|java)[[:space:]]+version[[:space:]]+"(1\.)?([0-9]+)[."+_-]'
  banner=$(NVD_API_KEY= "$1" -version 2>&1) || return 1
  [[ "$banner" =~ $pattern ]] || return 1
  printf '%s\n' "${BASH_REMATCH[3]}"
}

if ! major=$(java_major "${JAVA_HOME:+$JAVA_HOME/bin/}java"); then
  echo "[FAIL] Cannot determine the active Java version" >&2
  exit 1
fi
if [[ "$major" == 8 ]]; then
  scan_home="${DDD4J_CVE_JAVA_HOME:-${JAVA_HOME_17_X64:-}}"
  if [[ ! -x "$scan_home/bin/java" || -z "$scan_home" ]] || ! major=$(java_major "$scan_home/bin/java"); then
    echo "[FAIL] Java 8 requires a scanner JDK via DDD4J_CVE_JAVA_HOME or JAVA_HOME_17_X64" >&2
    exit 1
  fi
  export JAVA_HOME="$scan_home"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
if (( major < 11 )); then
  echo "[FAIL] Dependency-Check 13.1.0 requires Java 11 or later" >&2
  exit 1
fi
# 只关闭 FINAL 阶段的同产品文件分组。两次都逐文件报告，避免代表文件变化掩盖其他命中。
export MAVEN_OPTS="${MAVEN_OPTS:-} -Danalyzer.dependencybundling.enabled=false"
scanner=(
  ./mvnw -B -ntp -DskipTests -Pddd4j-release-cve org.owasp:dependency-check-maven:13.1.0:aggregate
  -DnvdApiKeyEnvironmentVariable=NVD_API_KEY
  -Dformat=ALL
  -DfailBuildOnCVSS=7 -DfailOnError=true
)
if [[ -n "${DDD4J_CVE_DATA_DIRECTORY:-}" ]]; then
  # Wrapper 直接启动 Maven，显式传参使各代 Maven 使用相同的缓存目录和请求间隔。
  mkdir -p "$DDD4J_CVE_DATA_DIRECTORY"
  scanner+=("-DdataDirectory=$DDD4J_CVE_DATA_DIRECTORY" -DnvdApiDelay=16000)
fi

rm -rf "${CVE_DIR}" && mkdir -p "${CVE_DIR}"
root=$(dirname "$CVE_DIR")
reviewed="$root/cve-reviewed"
rm -rf "$reviewed"
raw=("${scanner[@]}" -DoutputDirectory="$CVE_DIR" -Dodc.outputDirectory="$CVE_DIR")
run_raw_scan() (
  if [[ -z "${DDD4J_CVE_DATA_DIRECTORY:-}" ]]; then
    "${raw[@]}"
  else
    # 仅记失败类型，日志正常输出，不复制到报告或漏洞库。
    transient=$(mktemp)
    trap 'rm -f "$transient"' EXIT
    if "${raw[@]}" 2>&1 | awk -v flag="$transient" '
      /NVD Returned Status Code: (429|502|503|504|522)([^0-9]|$)/ { print "retry" > flag }
      { print; fflush() }
    '; then
      :
    else
      status=$?
      if [[ ! -s "$transient" || -e "$CVE_DIR/dependency-check-report.json" ]]; then
        exit "$status"
      fi
      echo "[WARN] Transient NVD failure without a JSON report. Retrying once in 60 seconds." >&2
      sleep 60
      "${raw[@]}"
    fi
  fi
)

# 仅允许 Dependency-Check 自身的阈值错误进入身份复核，其他错误原样返回。
reason=$(mktemp)
trap 'rm -f "$reason"' EXIT
result=0
run_raw_scan 2>&1 | awk -v flag="$reason" '
  /Failed to execute goal org[.]owasp:dependency-check-maven:13[.]1[.]0:aggregate/ { goal = 1 }
  goal && /CVSS score greater than or equal to .7[.]0./ { print "threshold" > flag }
  { print; fflush() }
' || result=$?
unset NVD_API_KEY
if (( result == 0 )) || { (( result == 1 )) && [[ -s "$reason" && -s "$CVE_DIR/dependency-check-report.json" ]]; }; then
  python3 -B scripts/cve_identity.py coverage "$CVE_DIR"
else
  exit "$result"
fi
if (( result == 0 )); then
  python3 -B scripts/dependencies/check_dependencies.py --root . --validate-scan "$CVE_DIR/dependency-check-report.json"
else
  python3 -B scripts/cve_identity.py prepare "$root"
  status=0
  "${scanner[@]}" -DautoUpdate=false -DoutputDirectory="$reviewed" -Dodc.outputDirectory="$reviewed" \
    -DsuppressionFiles="$reviewed/exact.xml" -DfailBuildOnUnusedSuppressionRule=true || status=$?
  python3 -B scripts/cve_identity.py verify "$root"
  if (( status != 0 )); then
    exit "$status"
  fi
fi
echo "[PASS] Original CVE reports retained in ${CVE_DIR}. CVSS 7.0 or higher blocks the build."
