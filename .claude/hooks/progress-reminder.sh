#!/usr/bin/env bash
# Stop hook: when a branch changed code but not lockhead/wiki/progress.md,
# ask Claude once per session to tick its card's row before finishing.
set -euo pipefail

input=$(cat)
field() { printf '%s' "$input" | python3 -I -c "import json,sys; print(json.load(sys.stdin).get('$1') or '')"; }

[ "$(field stop_hook_active)" = "True" ] && exit 0

cwd=$(field cwd)
cd "${cwd:-.}" 2>/dev/null || exit 0
git rev-parse --is-inside-work-tree >/dev/null 2>&1 || exit 0
root=$(git rev-parse --show-toplevel)
[ -f "$root/lockhead/wiki/progress.md" ] || exit 0

branch=$(git symbolic-ref --quiet --short HEAD 2>/dev/null || true)
case "$branch" in ""|main|master) exit 0 ;; esac

base=$(git merge-base HEAD origin/main 2>/dev/null || git merge-base HEAD main 2>/dev/null || true)
[ -n "$base" ] || exit 0

changed=$( { git diff --name-only "$base" HEAD; git diff --name-only HEAD; git ls-files --others --exclude-standard; } | sort -u )
[ -n "$changed" ] || exit 0

# Only code work counts; wiki-only or Claude-setup-only branches are skipped.
printf '%s\n' "$changed" | grep -v -E '^(lockhead/wiki/|\.claude/|CLAUDE\.md$)' | grep -q . || exit 0
printf '%s\n' "$changed" | grep -q -x 'lockhead/wiki/progress.md' && exit 0

session_id=$(field session_id)
marker="${TMPDIR:-/tmp}/lockhead-progress-reminder-${session_id:-unknown}"
[ -e "$marker" ] && exit 0
touch "$marker"

cat <<'EOF'
{"decision": "block", "reason": "This branch changes code but not lockhead/wiki/progress.md. If you have finished your task card (its acceptance criteria are met and its PR is open), tick that card's row in lockhead/wiki/progress.md: `[x]`, status `Done`, and the PR link. Change only your card's row, commit with --signoff, and push normally to the same PR. If the card is not finished yet, say so in one line and stop; the row is ticked in the last commit of the card's PR."}
EOF
