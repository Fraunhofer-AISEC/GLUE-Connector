#!/bin/sh

set -eu

RESULT_FILE="$(dirname "$0")/out/seed-result.env"

if [ ! -f "${RESULT_FILE}" ]; then
  echo "[test] FAIL: ${RESULT_FILE} not found — did seeding run?"
  exit 1
fi

. "${RESULT_FILE}"

if [ -z "${VCT:-}" ] || [ "${VCT}" = "UNKNOWN-SEE-STEP-5" ]; then
  echo "[test] FAIL: VCT is unset or a placeholder — issuer metadata lookup failed during seeding"
  exit 1
fi

echo "[test] seed-result.env present, VCT resolved: ${VCT}"
echo "[test] PASS"
