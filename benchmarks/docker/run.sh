#!/usr/bin/env bash
# Runs the same JMH suite on Linux in Docker (eclipse-temurin:25-jdk).
# Pre-flight runs on the host (power), since the container can't see it. Build first:
#   ./mvnw -q install -DskipTests && ./mvnw -q -f benchmarks/pom.xml package
#   benchmarks/docker/run.sh          (QUICK=1 for a smoke test)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
IMAGE=eclipse-temurin:25-jdk

POWER="unknown"
if [[ "$(uname -s)" == Darwin ]]; then
    POWER="$(pmset -g batt | head -1 | sed -E "s/.*'(.*)'.*/\1/")"
    [[ "$POWER" == "AC Power" ]] || { echo "abort: on $POWER, plug in first" >&2; exit 1; }
    if pmset -g | grep -Eq 'lowpowermode[[:space:]]+1'; then
        echo "abort: Low Power Mode is on" >&2; exit 1
    fi
fi

docker pull -q "$IMAGE" >/dev/null
DIGEST="$(docker image inspect --format '{{index .RepoDigests 0}}' "$IMAGE")"
COMMIT="$(git -C "$ROOT" rev-parse HEAD)"
DIRTY="$(git -C "$ROOT" status --porcelain | grep -qv '^??' && echo true || echo false)"

docker run --rm \
    -v "$ROOT/benchmarks:/bench" -w /bench \
    -e HOST_POWER="host $POWER" -e CONTAINER_IMAGE="$DIGEST" \
    -e GIT_COMMIT="$COMMIT" -e GIT_DIRTY="$DIRTY" -e QUICK="${QUICK:-}" \
    -e JAVA_HOME=/opt/java/openjdk \
    "$IMAGE" ./run.sh
