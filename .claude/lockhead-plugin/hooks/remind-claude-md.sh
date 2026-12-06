#!/usr/bin/env bash
# Stop hook: once per session, when the working tree has changes, ask Claude to
# record any durable lesson from this session in the nearest CLAUDE.md.
set -euo pipefail

input=$(cat)
field() { printf '%s' "$input" | python3 -I -c "import json,sys; print(json.load(sys.stdin).get('$1') or '')"; }

[ "$(field stop_hook_active)" = "True" ] && exit 0

session_id=$(field session_id)
cwd=$(field cwd)
marker="${TMPDIR:-/tmp}/lockhead-claude-md-reminder-${session_id:-unknown}"
[ -e "$marker" ] && exit 0

git -C "${cwd:-.}" rev-parse --is-inside-work-tree >/dev/null 2>&1 || exit 0
[ -z "$(git -C "${cwd:-.}" status --porcelain 2>/dev/null)" ] && exit 0

touch "$marker"
cat <<'EOF'
{"decision": "block", "reason": "Before stopping: did this session teach anything durable that a future session would otherwise get wrong (a pitfall, a scoped build or test command, a convention)? If so, add one short line to the CLAUDE.md of the module it concerns (create it if missing), and to the root CLAUDE.md only for a repository-wide pointer or dangerous pitfall. Keep both lean and do not record what the code or git history already says. If nothing qualifies, say so in one line and stop."}
EOF
