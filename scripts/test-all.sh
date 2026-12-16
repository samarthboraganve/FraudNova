#!/usr/bin/env bash
# Runs every test suite and prints a summary. Needs JDK 17+, Maven, Python 3.11+ and Node 20+ on your PATH.
# Usage: ./scripts/test-all.sh            (from the repository root)
set -u
root="$(cd "$(dirname "$0")/.." && pwd)"
failed=()

run() {
  local name="$1"; shift
  echo; echo "=== $name ==="
  if ( "$@" ); then echo "PASS: $name"; else echo "FAIL: $name"; failed+=("$name"); fi
}

for svc in user-service transaction-service fraud-service notification-service api-gateway; do
  run "java: $svc" bash -c "cd '$root/services/$svc' && mvn -B -q verify"
done
run "ml-service" bash -c "cd '$root/ml-service' && python -m pytest -q"
run "frontend tests" bash -c "cd '$root/frontend' && npm test --silent"
run "frontend build" bash -c "cd '$root/frontend' && npm run build --silent"

echo; echo "=============== SUMMARY ==============="
if [ ${#failed[@]} -eq 0 ]; then echo "All suites passed."; else printf 'FAILED: %s\n' "${failed[@]}"; exit 1; fi
