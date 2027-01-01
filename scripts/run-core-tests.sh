#!/usr/bin/env bash
# Compile and run the Forge-free core tests without building Minecraft.
# Optional overrides: STEVE_JUNIT_JAR, STEVE_GSON_JAR (paths to cached jars).
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
junit_version="1.11.4"
gson_version="2.10.1"
lib_dir="${TMPDIR:-/tmp}/steve-core-test-libs"
out_dir="${TMPDIR:-/tmp}/steve-core-test-classes"
mkdir -p "$lib_dir" "$out_dir"

junit_path="$lib_dir/junit-platform-console-standalone-$junit_version.jar"
gson_path="$lib_dir/gson-$gson_version.jar"

fetch_jar() {
    local source_path="$1" url="$2" target="$3" label="$4"
    if [[ -n "$source_path" && -f "$source_path" ]]; then
        cp "$source_path" "$target"
        return
    fi
    if [[ -f "$target" ]]; then
        return
    fi
    echo "Downloading $label ..."
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL -o "$target" "$url" || rm -f "$target"
    fi
    if [[ ! -f "$target" ]]; then
        echo "Could not download $label; set STEVE_JUNIT_JAR / STEVE_GSON_JAR to cached copies." >&2
        exit 1
    fi
}

fetch_jar "${STEVE_JUNIT_JAR:-}" \
    "https://repo.maven.apache.org/maven2/org/junit/platform/junit-platform-console-standalone/$junit_version/junit-platform-console-standalone-$junit_version.jar" \
    "$junit_path" "JUnit console"
fetch_jar "${STEVE_GSON_JAR:-}" \
    "https://repo.maven.apache.org/maven2/com/google/code/gson/gson/$gson_version/gson-$gson_version.jar" \
    "$gson_path" "Gson"

rm -rf "${out_dir:?}/"*
mapfile -t sources < <(find "$repo_root/src/core/java" -name '*.java'; find "$repo_root/src/test/java" -name '*.java' 2>/dev/null)
if [[ ${#sources[@]} -eq 0 ]]; then
    echo "No core or test sources found." >&2
    exit 1
fi

echo "Compiling ${#sources[@]} source files with javac --release 17 ..."
javac --release 17 -encoding UTF-8 -cp "$junit_path:$gson_path" -d "$out_dir" "${sources[@]}"

java -jar "$junit_path" execute \
    --class-path "$out_dir:$gson_path" \
    --scan-class-path "$out_dir" \
    --fail-if-no-tests \
    --details=summary
