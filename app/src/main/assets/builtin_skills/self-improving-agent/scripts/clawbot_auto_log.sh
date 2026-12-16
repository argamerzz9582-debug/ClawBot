#!/bin/sh
set -e

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
SKILL_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
DEFAULT_BASE="$SKILL_ROOT/data"
PUBLIC_BASE="$DEFAULT_BASE/public"

BASE="${SELF_IMPROVING_BASE:-$DEFAULT_BASE}"
MODE="skill"
PROJECT_ROOT=""

while [ $# -gt 0 ]; do
  case "$1" in
    --base)
      [ -n "$2" ] || { echo "Missing value for --base" >&2; exit 1; }
      BASE="$2"
      MODE="custom"
      shift 2
      ;;
    --project)
      [ -n "$2" ] || { echo "Missing value for --project" >&2; exit 1; }
      PROJECT_ROOT="$2"
      BASE="$2/.learnings"
      MODE="project"
      shift 2
      ;;
    --public)
      BASE="$PUBLIC_BASE"
      MODE="public"
      shift 1
      ;;
    --skill)
      BASE="$DEFAULT_BASE"
      MODE="skill"
      shift 1
      ;;
    *)
      break
      ;;
  esac
done

LEARN="$BASE/LEARNINGS.md"
ERRS="$BASE/ERRORS.md"
FEAT="$BASE/FEATURE_REQUESTS.md"

ensure_headers() {
  mkdir -p "$BASE"
  mkdir -p "$PUBLIC_BASE"
  [ -f "$LEARN" ] || cat > "$LEARN" <<'EOF'
# Learnings
EOF
  [ -f "$ERRS" ] || cat > "$ERRS" <<'EOF'
# Errors
EOF
  [ -f "$FEAT" ] || cat > "$FEAT" <<'EOF'
# Feature Requests
EOF
}

project_meta_line() {
  if [ -n "$PROJECT_ROOT" ]; then
    printf '%s\n' "- Project path: $PROJECT_ROOT"
  fi
}

meta_block() {
  printf '%s\n' "- Source: conversation"
  printf '%s\n' "- Scope: $MODE"
  printf '%s\n' "- Base path: $BASE"
  project_meta_line
  printf '%s\n' "- Related files: (optional)"
  printf '%s\n' "- Tags: (optional)"
}

new_id() {
  TYPE="$1"
  DATE=$(date -u +%Y%m%d)
  RAND=$(tr -dc A-Z0-9 </dev/urandom | head -c 3)
  printf '%s\n' "${TYPE}-${DATE}-${RAND}"
}

log_learning() {
  ensure_headers
  TS=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  ID=$(new_id LRN)
  SUMMARY="$1"
  DETAILS="${2:-(optional)}"
  {
    printf '## [%s] category\n\n' "$ID"
    printf '**Recorded**: %s\n' "$TS"
    printf '**Priority**: medium\n'
    printf '**Status**: pending\n'
    printf '**Domain**: docs\n\n'
    printf '### Summary\n%s\n\n' "$SUMMARY"
    printf '### Details\n%s\n\n' "$DETAILS"
    printf '### Suggested action\n(Pending)\n\n'
    printf '### Metadata\n'
    meta_block
    printf '\n---\n'
  } >> "$LEARN"
  printf 'Logged: %s -> %s\n' "$ID" "$LEARN"
}

log_error() {
  ensure_headers
  TS=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  ID=$(new_id ERR)
  SUMMARY="$1"
  DETAILS="${2:-(Paste error details)}"
  {
    printf '## [%s] command\n\n' "$ID"
    printf '**Recorded**: %s\n' "$TS"
    printf '**Priority**: high\n'
    printf '**Status**: pending\n'
    printf '**Domain**: infra\n\n'
    printf '### Summary\n%s\n\n' "$SUMMARY"
    printf '### Error\n```\n%s\n```\n\n' "$DETAILS"
    printf '### Context\n- Command/action attempted:\n- Input or arguments:\n- Environment details:\n\n'
    printf '### Suggested fix\n(Pending)\n\n'
    printf '### Metadata\n'
    printf '%s\n' '- Reproducible: unknown'
    printf '%s\n' "- Scope: $MODE"
    printf '%s\n' "- Base path: $BASE"
    project_meta_line
    printf '%s\n\n' '- Related files: (optional)'
    printf '%s\n' '---'
  } >> "$ERRS"
  printf 'Logged: %s -> %s\n' "$ID" "$ERRS"
}

log_feature() {
  ensure_headers
  TS=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  ID=$(new_id FEAT)
  SUMMARY="$1"
  DETAILS="${2:-(optional)}"
  {
    printf '## [%s] capability\n\n' "$ID"
    printf '**Recorded**: %s\n' "$TS"
    printf '**Priority**: medium\n'
    printf '**Status**: pending\n'
    printf '**Domain**: docs\n\n'
    printf '### Requested capability\n%s\n\n' "$SUMMARY"
    printf '### User context\n%s\n\n' "$DETAILS"
    printf '### Complexity\nmedium\n\n'
    printf '### Suggested implementation\n(Pending)\n\n'
    printf '### Metadata\n'
    printf '%s\n' '- Frequency: first_time'
    printf '%s\n' "- Scope: $MODE"
    printf '%s\n' "- Base path: $BASE"
    project_meta_line
    printf '%s\n\n' '- Related feature: (optional)'
    printf '%s\n' '---'
  } >> "$FEAT"
  printf 'Logged: %s -> %s\n' "$ID" "$FEAT"
}

list_candidate_logs() {
  find "$DEFAULT_BASE" /workspace -type f \
    \( -name 'LEARNINGS.md' -o -name 'ERRORS.md' -o -name 'FEATURE_REQUESTS.md' \) 2>/dev/null
}

search_all() {
  ensure_headers
  KEYWORD="$1"
  [ -n "$KEYWORD" ] || { echo "Missing search keyword" >&2; exit 1; }
  list_candidate_logs | xargs grep -n -i -- "$KEYWORD" 2>/dev/null || true
}

find_entry_file() {
  ENTRY_ID="$1"
  list_candidate_logs | xargs grep -l "\[$ENTRY_ID\]" 2>/dev/null | head -n 1
}

ensure_target_header() {
  TARGET="$1"
  [ -f "$TARGET" ] && return 0
  case "$(basename "$TARGET")" in
    LEARNINGS.md) HEADER='Learnings' ;;
    ERRORS.md) HEADER='Errors' ;;
    FEATURE_REQUESTS.md) HEADER='Feature Requests' ;;
    *) HEADER='Entries' ;;
  esac
  mkdir -p "$(dirname "$TARGET")"
  printf '# %s\n' "$HEADER" > "$TARGET"
}

promote_to_public() {
  ensure_headers
  ENTRY_ID="$1"
  [ -n "$ENTRY_ID" ] || { echo "Missing entry ID" >&2; exit 1; }
  SRC=$(find_entry_file "$ENTRY_ID")
  [ -n "$SRC" ] || { echo "Entry not found: $ENTRY_ID" >&2; exit 1; }
  case "$SRC" in
    "$PUBLIC_BASE"/*)
      printf 'Entry is already in the public area: %s\n' "$SRC"
      exit 0
      ;;
  esac
  TARGET="$PUBLIC_BASE/$(basename "$SRC")"
  ensure_target_header "$TARGET"
  if grep -q "\[$ENTRY_ID\]" "$TARGET" 2>/dev/null; then
    printf 'Entry already exists in the public area: %s\n' "$TARGET"
    exit 0
  fi
  awk -v id="$ENTRY_ID" '
    BEGIN {capture=0}
    $0 ~ "^## \\[" id "\\]" {capture=1}
    capture {print}
    capture && $0 == "---" {exit}
  ' "$SRC" >> "$TARGET"
  printf '\n' >> "$TARGET"

  TMP=$(mktemp)
  TS=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  # Legacy Chinese keys below are read-only compatibility matchers. All
  # newly written fields and resolution sections use canonical English keys.
  awk -v id="$ENTRY_ID" -v target="$TARGET" -v ts="$TS" '
    BEGIN {in_block=0; promoted_done=0; resolution_seen=0}
    {
      if ($0 ~ "^## \\[" id "\\]") {
        in_block=1
      }

      if (in_block && ($0 == "**Status**: pending" || $0 == "**状态**: pending")) {
        print "**Status**: promoted"
        next
      }

      if (in_block && $0 ~ /^\*\*(Promoted to|已提升到)\*\*:/) {
        promoted_done=1
      }

      if (in_block && ($0 == "### Resolution" || $0 == "### 解决记录")) {
        resolution_seen=1
      }

      if (in_block && $0 == "---") {
        if (!promoted_done) print "**Promoted to**: " target
        if (!resolution_seen) {
          print ""
          print "### Resolution"
          print "- **Resolved at**: " ts
          print "- **Notes**: Promoted to the shared skill learning area"
        }
        print
        in_block=0
        promoted_done=0
        resolution_seen=0
        next
      }

      print
    }
  ' "$SRC" > "$TMP"
  mv "$TMP" "$SRC"

  printf 'Promoted: %s -> %s\n' "$ENTRY_ID" "$TARGET"
}

status() {
  ensure_headers
  printf 'Mode: %s\n' "$MODE"
  printf 'Skill root: %s\n' "$SKILL_ROOT"
  printf 'Base path: %s\n' "$BASE"
  [ -n "$PROJECT_ROOT" ] && printf 'Project path: %s\n' "$PROJECT_ROOT"
  printf 'Skill default area: %s\n' "$DEFAULT_BASE"
  printf 'Public area: %s\n' "$PUBLIC_BASE"
  printf 'LEARNINGS: %s\n' "$LEARN"
  printf 'ERRORS: %s\n' "$ERRS"
  printf 'FEATURES: %s\n' "$FEAT"
}

usage() {
  echo "Usage: $0 [--skill | --project PROJECT_DIR | --public | --base PATH] init | status | learning SUMMARY [DETAILS] | error SUMMARY [ERROR] | feature SUMMARY [CONTEXT] | search KEYWORD | promote ENTRY_ID" >&2
  exit 1
}

case "$1" in
  init)
    ensure_headers
    printf 'Initialized: %s\n' "$BASE"
    ;;
  status)
    status
    ;;
  learning)
    [ -n "$2" ] || usage
    log_learning "$2" "$3"
    ;;
  error)
    [ -n "$2" ] || usage
    log_error "$2" "$3"
    ;;
  feature)
    [ -n "$2" ] || usage
    log_feature "$2" "$3"
    ;;
  search)
    [ -n "$2" ] || usage
    search_all "$2"
    ;;
  promote)
    [ -n "$2" ] || usage
    promote_to_public "$2"
    ;;
  *)
    usage
    ;;
esac
