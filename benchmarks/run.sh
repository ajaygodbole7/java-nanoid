#!/usr/bin/env bash
# Runs the JMH suite and saves results plus an environment record.
#
#   ./mvnw -q install -DskipTests && ./mvnw -q -f benchmarks/pom.xml package
#   benchmarks/run.sh            # full run (about 25 minutes)
#   QUICK=1 benchmarks/run.sh    # smoke test only; results are marked QUICK and are not evidence
#
# Works on macOS and on Linux (benchmarks/docker/run.sh runs it inside a container).
set -euo pipefail

cd "$(dirname "$0")"
JAR=target/benchmarks.jar
[[ -f "$JAR" ]] || { echo "missing $JAR: build it first (see header)" >&2; exit 1; }
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
OS="$(uname -s)"

json() { printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e 's/"/\\"/g' | tr '\n' ' '; }

# --- pre-flight (macOS): never benchmark on battery or in Low Power Mode -------------
POWER="${HOST_POWER:-unknown}"
if [[ "$OS" == Darwin ]]; then
    POWER="$(pmset -g batt | head -1 | sed -E "s/.*'(.*)'.*/\1/")"
    [[ "$POWER" == "AC Power" ]] || { echo "abort: on $POWER, plug in first" >&2; exit 1; }
    if pmset -g | grep -Eq 'lowpowermode[[:space:]]+1'; then
        echo "abort: Low Power Mode is on" >&2; exit 1
    fi
fi

# --- hardware, so thread counts are derived, never hard-coded ------------------------
if [[ "$OS" == Darwin ]]; then
    CPU="$(sysctl -n machdep.cpu.brand_string)"
    P_CORES="$(sysctl -n hw.perflevel0.physicalcpu)"
    E_CORES="$(sysctl -n hw.perflevel1.physicalcpu 2>/dev/null || echo 0)"
    ALL_CORES="$(sysctl -n hw.ncpu)"
    MEM_BYTES="$(sysctl -n hw.memsize)"
    OS_VERSION="macOS $(sw_vers -productVersion)"
else
    CPU="$( (lscpu 2>/dev/null | sed -n 's/^Model name:[[:space:]]*//p' | head -1) || true)"
    if [[ -z "$CPU" || "$CPU" == "-" ]]; then # ARM VMs often report no model name
        CPU="$( (lscpu 2>/dev/null | sed -n 's/^Vendor ID:[[:space:]]*//p' | head -1) || true) $(uname -m)"
    fi
    ALL_CORES="$(nproc)"
    P_CORES="$ALL_CORES" # Linux reports no performance/efficiency split here
    E_CORES=0
    MEM_BYTES="$(( $(sed -n 's/^MemTotal:[[:space:]]*\([0-9]*\).*/\1/p' /proc/meminfo) * 1024 ))"
    OS_VERSION="$(. /etc/os-release && echo "$PRETTY_NAME") (kernel $(uname -r))"
fi
THREADS="$(printf '%s\n' 1 "$P_CORES" "$ALL_CORES" | awk '!seen[$0]++' | tr '\n' ' ')"

# --- JMH settings: multiple forks, warm-up, fixed heap, pre-touch; 99.9% CI is JMH's default
JVM_ARGS="-Xms2g -Xmx2g -XX:+AlwaysPreTouch"
if [[ -n "${QUICK:-}" ]]; then
    JMH=(-f 1 -wi 1 -w 1s -i 1 -r 1s); MODE=QUICK
else
    JMH=(-f 3 -wi 5 -w 2s -i 5 -r 2s); MODE=FULL
fi

STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT="results/$STAMP-$(echo "$OS" | tr '[:upper:]' '[:lower:]')${QUICK:+-quick}"
mkdir -p "$OUT"
COMMIT="${GIT_COMMIT:-$(git rev-parse HEAD 2>/dev/null || echo unknown)}"
DIRTY="${GIT_DIRTY:-$(git status --porcelain 2>/dev/null | grep -qv '^??' && echo true || echo false)}"

cat > "$OUT/environment.json" <<EOF
{
  "mode": "$MODE",
  "timestamp": "$STAMP",
  "os": "$(json "$OS_VERSION")",
  "arch": "$(uname -m)",
  "cpu": "$(json "$CPU")",
  "performanceCores": $P_CORES,
  "efficiencyCores": $E_CORES,
  "logicalCpus": $ALL_CORES,
  "memoryBytes": $MEM_BYTES,
  "power": "$(json "$POWER")",
  "container": "$(json "${CONTAINER_IMAGE:-none}")",
  "java": "$(json "$("$JAVA" -version 2>&1)")",
  "jvmArgs": "$JVM_ARGS",
  "jmhArgs": "$(json "${JMH[*]}")",
  "threadCounts": "$(json "$THREADS")",
  "gitCommit": "$COMMIT",
  "gitDirty": $DIRTY
}
EOF
echo "environment: $OUT/environment.json"; cat "$OUT/environment.json"

bench() { # name, threads, pattern
    echo "=== $1 (threads: $2)"
    "$JAVA" -jar "$JAR" "$3" "${JMH[@]}" -t "$2" -jvmArgs "$JVM_ARGS" -rf json -rff "$OUT/$1.json"
}

bench single 1 'IdVsUuidBenchmark|SamplerBenchmark'
for t in $THREADS; do
    bench "contention-t$t" "$t" ContentionBenchmark
done
bench virtual-threads 1 VirtualThreadBenchmark

echo "done: $OUT"
