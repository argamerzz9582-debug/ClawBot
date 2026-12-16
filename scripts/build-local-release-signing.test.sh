#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
TEMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TEMP_DIR"' EXIT

# Source the production functions without running the release build.
awk '/^write_sha256\(\)/ { exit } { print }' \
  "$ROOT_DIR/scripts/build-local-release.sh" > "$TEMP_DIR/functions.sh"
# shellcheck disable=SC1090
source "$TEMP_DIR/functions.sh"

assert_signing_value() {
  local expected="$1"
  shift
  (
    unset CLAWBOT_RELEASE_STORE_FILE CLAWBOT_RELEASE_STORE_PWD
    unset CLAWBOT_RELEASE_KEY_ALIAS CLAWBOT_RELEASE_KEY_PWD
    unset OMNI_RELEASE_STORE_FILE OMNI_RELEASE_STORE_PWD
    unset OMNI_RELEASE_KEY_ALIAS OMNI_RELEASE_KEY_PWD
    "$@"
    load_release_signing_properties
    [[ "$CLAWBOT_RELEASE_STORE_FILE" == "$expected" ]]
    [[ "$CLAWBOT_RELEASE_STORE_PWD" == "${expected}-store-password" ]]
    [[ "$CLAWBOT_RELEASE_KEY_ALIAS" == "${expected}-alias" ]]
    [[ "$CLAWBOT_RELEASE_KEY_PWD" == "${expected}-key-password" ]]
  )
}

write_properties() {
  local file="$1"
  local prefix="$2"
  local label="$3"
  mkdir -p "$(dirname "$file")"
  cat > "$file" <<EOF
${prefix}_STORE_FILE=${label}
${prefix}_STORE_PWD=${label}-store-password
${prefix}_KEY_ALIAS=${label}-alias
${prefix}_KEY_PWD=${label}-key-password
EOF
}

export HOME="$TEMP_DIR/home"
ROOT_DIR="$TEMP_DIR/project"
mkdir -p "$HOME/.gradle" "$ROOT_DIR"
write_properties "$HOME/.gradle/gradle.properties" CLAWBOT_RELEASE canonical-user-gradle
write_properties "$ROOT_DIR/gradle.properties" CLAWBOT_RELEASE canonical-project-gradle

export CLAWBOT_RELEASE_STORE_FILE=canonical-env
export CLAWBOT_RELEASE_STORE_PWD=canonical-env-store-password
export CLAWBOT_RELEASE_KEY_ALIAS=canonical-env-alias
export CLAWBOT_RELEASE_KEY_PWD=canonical-env-key-password
export OMNI_RELEASE_STORE_FILE=legacy-env
export OMNI_RELEASE_STORE_PWD=legacy-env-store-password
export OMNI_RELEASE_KEY_ALIAS=legacy-env-alias
export OMNI_RELEASE_KEY_PWD=legacy-env-key-password
load_release_signing_properties
[[ "$CLAWBOT_RELEASE_STORE_FILE" == canonical-env ]]
[[ "$CLAWBOT_RELEASE_KEY_PWD" == canonical-env-key-password ]]
unset CLAWBOT_RELEASE_STORE_FILE CLAWBOT_RELEASE_STORE_PWD
unset CLAWBOT_RELEASE_KEY_ALIAS CLAWBOT_RELEASE_KEY_PWD

set_legacy_env() {
  export OMNI_RELEASE_STORE_FILE=legacy-env
  export OMNI_RELEASE_STORE_PWD=legacy-env-store-password
  export OMNI_RELEASE_KEY_ALIAS=legacy-env-alias
  export OMNI_RELEASE_KEY_PWD=legacy-env-key-password
}

# Every canonical source outranks every legacy source, including legacy env.
assert_signing_value canonical-user-gradle set_legacy_env
rm "$HOME/.gradle/gradle.properties"
assert_signing_value canonical-project-gradle set_legacy_env
rm "$ROOT_DIR/gradle.properties"

# Legacy environment still outranks legacy Gradle configuration.
write_properties "$HOME/.gradle/gradle.properties" OMNI_RELEASE legacy-user-gradle
assert_signing_value legacy-env set_legacy_env
unset OMNI_RELEASE_STORE_FILE OMNI_RELEASE_STORE_PWD
unset OMNI_RELEASE_KEY_ALIAS OMNI_RELEASE_KEY_PWD
write_properties "$HOME/.gradle/gradle.properties" OMNI_RELEASE legacy-user-gradle
write_properties "$ROOT_DIR/gradle.properties" OMNI_RELEASE legacy-project-gradle
assert_signing_value legacy-user-gradle true
rm "$HOME/.gradle/gradle.properties"
assert_signing_value legacy-project-gradle true

printf 'ok - canonical release signing precedence and legacy fallback\n'
