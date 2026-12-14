#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
GODOT="${GODOT:-/Users/user/Applications/Godot.app/Contents/MacOS/Godot}"
exec "$GODOT" --path "$ROOT" "$@"