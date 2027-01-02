#!/usr/bin/env bash
# friday-gate.sh <base-ref> [head-ref]
# Rejects Builder PRs that cheat. Reads git history only; never runs PR code.
set -euo pipefail

BASE=${1:?usage: friday-gate.sh <base-ref> [head-ref]}
HEAD_REF=${2:-HEAD}
MAX_LINES=${MAX_LINES:-600}
PROTECTED='^\.github/|^scripts/friday-gate\.sh$|\.(jks|keystore)$'
TESTS='(^|/)src/(test|androidTest)/'
ACCEPT='(^|/)acceptance/'
TEST_SPECS=(':(glob)**/src/test/**' ':(glob)**/src/androidTest/**')

g() { git -c core.quotePath=false "$@"; }
MB=$(g merge-base "$BASE" "$HEAD_REF")
fail=0
err() { echo "BLOCKED: $*"; fail=1; }
diff_lines_of() { local f=$1; shift; g diff -U0 --no-renames --diff-filter="$f" "$MB" "$HEAD_REF" -- "$@" | grep -vE '^(\+\+\+|---) ' || true; }
diff_lines() { diff_lines_of AMD "$@"; }

new_acceptance=0
# --no-renames: a moved test shows up as a delete, so it cannot slip through
while IFS=$'\t' read -r status path; do
  if [[ $path =~ $PROTECTED ]]; then err "protected file touched: $path"; fi
  [[ $path =~ $TESTS ]] || continue
  if [[ $status == D ]]; then err "test deleted or moved: $path"; fi
  [[ $path =~ $ACCEPT ]] || continue
  if [[ $status == M ]]; then err "existing acceptance test changed: $path"; fi
  if [[ $status == A ]]; then
    new_acceptance=1
    first=$(g log --reverse --format=%H --diff-filter=A "$MB..$HEAD_REF" -- "$path")
    first=${first%%$'\n'*}
    g diff --quiet "$first" "$HEAD_REF" -- "$path" || err "acceptance test edited after it was written: $path"
  fi
done < <(g diff --no-renames --name-status "$MB" "$HEAD_REF")

tests=$(diff_lines "${TEST_SPECS[@]}")
prod=$(diff_lines ':(glob)**/src/main/**')

if grep -qE '^\+.*(@Ignore|@Disabled|assumeTrue\(false)' <<<"$tests"; then err "a test is being skipped"; fi
# count only edited tests, so a new test file cannot hide removed assertions
edited=$(diff_lines_of M "${TEST_SPECS[@]}")
gone=$(grep -cE '^-.*(assert|verify)' <<<"$edited" || true)
came=$(grep -cE '^\+.*(assert|verify)' <<<"$edited" || true)
if (( gone > came )); then err "assertions removed ($gone out, $came in)"; fi
if grep -qE '^\+.*(\b(Fake|Mock|Stub)[A-Z][A-Za-z]*|TODO\(|NotImplementedError)' <<<"$prod"; then
  err "fake or unfinished code in production source"
fi
if grep -q '^+' <<<"$prod" && (( new_acceptance == 0 )); then
  err "production code changed without a new acceptance test"
fi

total=$(g diff --numstat "$MB" "$HEAD_REF" | awk '$1!="-"{s+=$1+$2} END{print s+0}')
if (( total > MAX_LINES )); then err "diff is $total lines (max $MAX_LINES): split the task"; fi

if (( fail )); then exit 1; fi
echo "gate passed ($total lines)"
