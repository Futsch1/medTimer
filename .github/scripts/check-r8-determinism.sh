#!/usr/bin/env bash

set -euo pipefail

runs=${RUNS:-10}
if [[ ! $runs =~ ^([2-9]|[1-9][0-9]+)$ ]]; then
    echo "RUNS must be an integer of at least 2; got '$runs'." >&2
    exit 2
fi

repo_root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
cd "$repo_root"

gradle_task=:app:minifyFossReleaseWithR8
dex=${DEX:-app/build/intermediates/dex/fossRelease/minifyFossReleaseWithR8/classes.dex}
map_ids=$(mktemp)
trap 'rm -f "$map_ids"' EXIT

./gradlew "$gradle_task"

for ((run = 1; run <= runs; run++)); do
    if ((run > 1)); then
        ./gradlew "$gradle_task" --rerun-tasks -q
    fi

    if [[ ! -s $dex ]]; then
        echo "R8 output not found: $dex" >&2
        exit 1
    fi

    map_id=$(grep -aoE '"pg-map-id":"[0-9a-f]+"' "$dex" | cut -d '"' -f 4 | head -n 1 || true)
    if [[ -z $map_id ]]; then
        echo "No R8 pg-map-id found in $dex" >&2
        exit 1
    fi

    printf 'run %d: %s\n' "$run" "$map_id"
    printf '%s\n' "$map_id" >> "$map_ids"
done

distinct=$(sort -u "$map_ids" | wc -l)
if ((distinct != 1)); then
    echo "R8 produced $distinct distinct map IDs across $runs runs; F-Droid reproducible builds may fail intermittently." >&2
    sort "$map_ids" | uniq -c >&2
    exit 1
fi

printf 'R8 map ID stable across %s runs.\n' "$runs"
