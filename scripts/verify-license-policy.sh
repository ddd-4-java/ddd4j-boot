#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REPORT_DIR="${DDD4J_REPORT_DIR:-${ROOT_DIR}/target/release-quality}"
LICENSE_FILE="${REPORT_DIR}/licenses/THIRD-PARTY.txt"
SBOM_FILE="${REPORT_DIR}/sbom/ddd4j-sbom.json"
VIOLATIONS_FILE="${REPORT_DIR}/licenses/THIRD-PARTY-policy-violations.txt"

cd "${ROOT_DIR}"
if [[ ! -s "${LICENSE_FILE}" ]]; then
  ./scripts/generate-license-report.sh
fi
if [[ ! -s "${SBOM_FILE}" ]]; then
  ./scripts/generate-sbom.sh --full-reactor
fi

python3 -B scripts/check-license-policy.py --distribution-root "${ROOT_DIR}" \
  --report "${LICENSE_FILE}" \
  --sbom "${SBOM_FILE}" \
  --selections "${ROOT_DIR}/config/license-selections.tsv" \
  --build-tool-exclusions "${ROOT_DIR}/config/license-build-tool-exclusions.tsv" \
  --runtime-repository "${DDD4J_RUNTIME_REPOSITORY:-$HOME/.m2/repository}" \
  --violations "${VIOLATIONS_FILE}"
