#!/usr/bin/env bash
#
# run-license-check.sh
#
# Sequentially clones a list of repositories and, for each one, runs the
# license-checker plugin appropriate to that repository's build tool
# (Gradle's `checkLicenses` task, or the Maven plugin's `check` goal).
#
# Usage:
#   ./run-license-check.sh [options]
#
# Options:
#   -f, --file <path>     Repository list file (default: repos.txt, next to this script)
#   -d, --dest <path>     Directory to clone repositories into (default: ./checkouts)
#   -k, --keep-existing   If a repo's checkout directory already exists, reuse it
#                         (git fetch + reset) instead of deleting and re-cloning it
#   -c, --continue        Keep processing remaining repositories after a failure
#                         (default: stop at the first failure)
#       --gradle-task <name>   Gradle task to run (default: checkLicenses)
#       --maven-goal <ga:goal> Maven plugin goal to invoke, as groupId:artifactId[:version]:goal
#                              (default: com.github.curiousoddman.llc:license-checker-maven-plugin:check)
#   -h, --help             Show this help and exit
#
# Repository list file format (see repos.txt.example):
#   <git-url> [branch]
#   Lines starting with # and blank lines are ignored.
#
# Exit status: 0 if every repository's check passed, 1 otherwise.

set -uo pipefail

# ---------------------------------------------------------------------------
# Defaults
# ---------------------------------------------------------------------------

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" &>/dev/null && pwd)"
REPOS_FILE="${SCRIPT_DIR}/repos.txt"
DEST_DIR="./checkouts"
KEEP_EXISTING=0
CONTINUE_ON_FAILURE=0
GRADLE_TASK="checkLicenses"
MAVEN_PLUGIN_GOAL="com.github.curious-odd-man.llcc:license-checker-maven-plugin:check"

# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

log()  { printf '[%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*"; }
info() { log "INFO  $*"; }
warn() { log "WARN  $*" >&2; }
err()  { log "ERROR $*" >&2; }

print_usage() {
    sed -n '2,28p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

# ---------------------------------------------------------------------------
# Argument parsing
# ---------------------------------------------------------------------------

while [[ $# -gt 0 ]]; do
    case "$1" in
        -f|--file)
            REPOS_FILE="$2"; shift 2 ;;
        -d|--dest)
            DEST_DIR="$2"; shift 2 ;;
        -k|--keep-existing)
            KEEP_EXISTING=1; shift ;;
        -c|--continue)
            CONTINUE_ON_FAILURE=1; shift ;;
        --gradle-task)
            GRADLE_TASK="$2"; shift 2 ;;
        --maven-goal)
            MAVEN_PLUGIN_GOAL="$2"; shift 2 ;;
        -h|--help)
            print_usage; exit 0 ;;
        *)
            err "Unknown argument: $1"
            print_usage
            exit 2 ;;
    esac
done

if [[ ! -f "$REPOS_FILE" ]]; then
    err "Repository list file not found: $REPOS_FILE"
    err "Copy scripts/repos.txt.example to $REPOS_FILE and edit it, or pass --file <path>."
    exit 2
fi

for cmd in git; do
    command -v "$cmd" >/dev/null 2>&1 || { err "'$cmd' is required but not found on PATH."; exit 2; }
done

mkdir -p "$DEST_DIR"

# ---------------------------------------------------------------------------
# Per-repository steps
# ---------------------------------------------------------------------------

# Derives a filesystem-friendly directory name from a git URL, e.g.
# git@github.com:example-org/service-a.git -> service-a
repo_dir_name() {
    local url="$1"
    local name="${url##*/}"
    name="${name%.git}"
    printf '%s\n' "$name"
}

# Clones (or updates) one repository. Echoes the checkout path on success.
clone_repo() {
    local url="$1" branch="$2" dest="$3"

    if [[ -d "$dest/.git" ]]; then
        if [[ "$KEEP_EXISTING" -eq 1 ]]; then
            info "Reusing existing checkout at $dest (fetch + reset)"
            git -C "$dest" fetch --depth 1 origin "${branch:-HEAD}" || return 1
            git -C "$dest" reset --hard FETCH_HEAD || return 1
            return 0
        fi
        info "Removing existing checkout at $dest"
        rm -rf -- "$dest"
    fi

    info "Cloning $url${branch:+ (branch: $branch)} -> $dest"
    if [[ -n "$branch" ]]; then
        git clone --depth 1 --branch "$branch" -- "$url" "$dest"
    else
        git clone --depth 1 -- "$url" "$dest"
    fi
}

# Detects the build tool used by the checked-out repo at $1 and runs the
# license-checker plugin appropriate to it. Returns the command's exit status.
run_license_check() {
    local dir="$1"

    if [[ -f "$dir/build.gradle.kts" || -f "$dir/build.gradle" ]]; then
        info "Detected Gradle project; running './gradlew $GRADLE_TASK'"
        if [[ -x "$dir/gradlew" ]]; then
            ( cd "$dir" && ./gradlew "$GRADLE_TASK" --stacktrace )
        elif command -v gradle >/dev/null 2>&1; then
            warn "No Gradle wrapper found in $dir; falling back to system 'gradle'"
            ( cd "$dir" && gradle "$GRADLE_TASK" --stacktrace )
        else
            err "Neither ./gradlew nor a system 'gradle' installation was found for $dir"
            return 127
        fi
        return $?
    fi

    if [[ -f "$dir/pom.xml" ]]; then
        info "Detected Maven project; running 'mvn $MAVEN_PLUGIN_GOAL'"
        if [[ -x "$dir/mvnw" ]]; then
            ( cd "$dir" && ./mvnw "$MAVEN_PLUGIN_GOAL" )
        elif command -v mvn >/dev/null 2>&1; then
            warn "No Maven wrapper found in $dir; falling back to system 'mvn'"
            ( cd "$dir" && mvn "$MAVEN_PLUGIN_GOAL" )
        else
            err "Neither ./mvnw nor a system 'mvn' installation was found for $dir"
            return 127
        fi
        return $?
    fi

    warn "Could not detect a Gradle or Maven project in $dir (no build.gradle[.kts] or pom.xml); skipping"
    return 99
}

# ---------------------------------------------------------------------------
# Main loop
# ---------------------------------------------------------------------------

declare -a RESULTS=()
TOTAL=0
FAILED=0

while IFS= read -r raw_line || [[ -n "$raw_line" ]]; do
    line="$(printf '%s' "$raw_line" | sed 's/^[[:space:]]*//; s/[[:space:]]*$//')"
    [[ -z "$line" || "$line" == \#* ]] && continue

    url="$(printf '%s' "$line" | awk '{print $1}')"
    branch="$(printf '%s' "$line" | awk '{print $2}')"

    TOTAL=$((TOTAL + 1))
    name="$(repo_dir_name "$url")"
    dest="${DEST_DIR%/}/${name}"

    echo
    info "=== [$TOTAL] $url ${branch:+(branch: $branch)} ==="

    if ! clone_repo "$url" "$branch" "$dest"; then
        err "Failed to clone $url"
        RESULTS+=("FAIL(clone)  $url")
        FAILED=$((FAILED + 1))
        [[ "$CONTINUE_ON_FAILURE" -eq 1 ]] && continue || break
    fi

    if run_license_check "$dest"; then
        info "License check passed for $url"
        RESULTS+=("PASS         $url")
    else
        status=$?
        if [[ "$status" -eq 99 ]]; then
            RESULTS+=("SKIP         $url")
        else
            err "License check failed for $url (exit code $status)"
            RESULTS+=("FAIL(check)  $url")
            FAILED=$((FAILED + 1))
            [[ "$CONTINUE_ON_FAILURE" -eq 1 ]] || break
        fi
    fi
done < "$REPOS_FILE"

# ---------------------------------------------------------------------------
# Summary
# ---------------------------------------------------------------------------

echo
info "=== Summary ($((TOTAL - FAILED))/$TOTAL passed) ==="
for r in "${RESULTS[@]}"; do
    printf '  %s\n' "$r"
done

[[ "$FAILED" -eq 0 ]]
