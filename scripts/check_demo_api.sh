#!/usr/bin/env bash
set -euo pipefail

port=${1:-8080}
if [[ ! "$port" =~ ^[1-9][0-9]{0,4}$ ]] || (( port > 65535 )); then
    echo 'Usage: bash scripts/check_demo_api.sh [port]' >&2
    exit 2
fi

api="http://127.0.0.1:$port"
http=(curl --noproxy '*' -fsS --max-time 10)
status=$("${http[@]}" -o /dev/null -w '%{http_code}' "$api/healthz")
if [[ "$status" != 204 ]]; then
    echo "Expected HTTP 204 on /healthz, received $status." >&2
    exit 1
fi

"${http[@]}" -H 'Content-Type: application/json' \
    --data '{"officialStudentIds":["E01","E02"],"recognizedStudentIds":["E02","E99"]}' \
    "$api/api/presences/preview.csv" |
    diff -u <(printf 'studentId,status\r\n"E01",A\r\n"E02",P\r\n') -
echo 'Demo API verified: health check and synthetic P/A preview.'
