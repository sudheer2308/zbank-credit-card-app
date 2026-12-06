#!/usr/bin/env bash
cd "$(dirname "$0")/.."
if [ -f logs/pids ]; then
  while read -r pid; do
    [ -n "$pid" ] && pkill -P "$pid" 2>/dev/null; [ -n "$pid" ] && kill "$pid" 2>/dev/null
  done < logs/pids
  : > logs/pids
fi
docker compose down
echo "Stopped."
