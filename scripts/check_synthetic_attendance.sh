#!/usr/bin/env bash
# Run with a fresh local roster. Optionally pass two synthetic portraits for the model server.
set -euo pipefail

session=00000000-0000-4000-8000-000000000001
api=http://127.0.0.1:8080/api
image=$(mktemp)
trap 'rm -f "$image"' EXIT
python3 scripts/seed_synthetic_swift.py "$@" > "$image"

photo=$(curl -fsS --max-time 10 -F "file=@$image;type=image/png" -F "sessionId=$session" "$api/photos")
event=
for ((attempt=0; attempt<30; attempt++)); do
    event=$(psql -XAt -h 127.0.0.1 -v ON_ERROR_STOP=1 -v "photo=$photo" \
        <<<"SELECT event_id FROM recognition_result WHERE photo_id = :'photo';")
    [[ -n "$event" ]] && break
    sleep 1
done
if [[ -z "$event" ]]; then
    echo 'No recognition result arrived within 30 seconds.' >&2
    exit 1
fi

curl -fsS --max-time 10 -X POST "$api/presences/finalize?eventId=$event&minimumScore=0.8"
curl -fsS --max-time 10 "$api/presences/finalized.csv?sessionId=$session" |
    diff - <(printf 'studentId,status\r\n"E01",A\r\n"E02",P\r\n')
echo 'Synthetic CSV verified: E01 absent, E02 present.'
