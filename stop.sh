#!/usr/bin/env bash
set -euo pipefail
SERVER="${SERVER:-root@87.106.151.202}"
ssh "$SERVER" 'cd /opt/wisla-wycena && docker compose stop && docker compose ps -a'
echo "Wycena zatrzymana. Dane zachowane. Aby wznowić: docker compose up -d w /opt/wisla-wycena na VPS."
