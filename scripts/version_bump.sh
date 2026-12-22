#!/bin/bash
set -euo pipefail

PROPERTY_NAME=${1:-version.app}
VERSION_FILE=${2:-version.properties}

fail() {
  printf '%s\n' "$*" >&2
  exit 1
}

if [[ $# -gt 2 || ! "$PROPERTY_NAME" =~ ^[a-z][a-zA-Z0-9_.]*$ ]]; then
  fail "Usage: scripts/version_bump.sh [property.name] [tracked-version-file]"
fi

command -v python3 >/dev/null || fail "Python 3 is required to update version properties."
ROOT=$(git rev-parse --show-toplevel) || fail "Run from the repository root."
[[ "$(pwd -P)" == "$(cd "$ROOT" && pwd -P)" ]] || fail "Run from the repository root."
[[ "$(git symbolic-ref --quiet --short HEAD || true)" == main ]] || fail "Version bumps must be run on main."
STATUS=$(git status --porcelain --untracked-files=normal) || fail "Could not inspect the working tree."
[[ -z "$STATUS" ]] || fail "Working tree is not clean. Commit or stash your changes before bumping the version."

# Fetch and fast-forward only. Never discard changes or push unrelated local
# commits. An ordinary (non-forced) push protects concurrent remote updates.
git fetch --quiet origin refs/heads/main
REMOTE_HEAD=$(git rev-parse FETCH_HEAD)
git merge-base --is-ancestor HEAD "$REMOTE_HEAD" || fail "Local main is ahead of or diverged from origin/main. Resolve it before bumping the version."
git merge --ff-only --quiet "$REMOTE_HEAD"

[[ -f "$VERSION_FILE" && ! -L "$VERSION_FILE" ]] || fail "The version file must be a regular file."
git --literal-pathspecs ls-files --error-unmatch -- "$VERSION_FILE" >/dev/null 2>&1 || fail "The version file must be tracked by Git."

# Match the exact property and preserve unrelated bytes, CRLF and a missing
# final newline. Python's integer arithmetic handles long property values
# without Bash's octal interpretation of leading zeroes.
NEW_VERSION=$(python3 - "$VERSION_FILE" "$PROPERTY_NAME" <<'PY'
from pathlib import Path
import re
import stat
import sys
import tempfile

file = Path(sys.argv[1])
key = sys.argv[2].encode("ascii")
lines = file.read_bytes().splitlines(keepends=True)
prefix = key + b"="
matches = [i for i, line in enumerate(lines) if line.startswith(prefix)]
if len(matches) != 1:
    raise SystemExit("Expected exactly one occurrence of the requested property.")

index = matches[0]
line = lines[index]
match = re.fullmatch(re.escape(prefix) + rb"([0-9]+)(\r?\n)?", line)
if not match:
    raise SystemExit("The requested property must contain an unsigned decimal integer.")
try:
    new_version = str(int(match.group(1), 10) + 1)
except ValueError:
    raise SystemExit("The requested version value is too large.") from None
lines[index] = prefix + new_version.encode("ascii") + (match.group(2) or b"")
# Stage the revised contents beside the original, preserving its mode.
# If writing fails, the tracked version file is left intact.
temporary = None
try:
    with tempfile.NamedTemporaryFile(dir=file.parent, prefix=".version-bump-",
                                     delete=False) as handle:
        temporary = Path(handle.name)
        handle.write(b"".join(lines))
    temporary.chmod(stat.S_IMODE(file.stat().st_mode))
    temporary.replace(file)
finally:
    if temporary is not None:
        try:
            temporary.unlink()
        except FileNotFoundError:
            pass
print(new_version)
PY
)

if [[ "$PROPERTY_NAME" == "version.app" ]]; then
  COMMIT_MESSAGE="Version bump to \`$NEW_VERSION\`"
else
  COMMIT_MESSAGE="Bump \`$PROPERTY_NAME\` to \`$NEW_VERSION\`"
fi
printf '%s\n' "$COMMIT_MESSAGE"
git --literal-pathspecs commit --only -m "$COMMIT_MESSAGE" -- "$VERSION_FILE"
git push origin HEAD:refs/heads/main
