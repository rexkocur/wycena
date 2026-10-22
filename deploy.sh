#!/usr/bin/env bash
set -euo pipefail

SERVER="root@87.106.151.202"
REMOTE_DIR="/opt/wisla-wycena"

echo ">>> Pakowanie projektu..."
tar --exclude='.git' \
    --exclude='*/node_modules' \
    --exclude='*/target' \
    --exclude='*/__pycache__' \
    -czf /tmp/wisla-wycena.tar.gz -C "$(dirname "$0")" .

echo ">>> Wysyłanie na serwer..."
ssh "$SERVER" "mkdir -p $REMOTE_DIR"
scp /tmp/wisla-wycena.tar.gz "$SERVER:/tmp/"

echo ">>> Rozpakowywanie i uruchamianie..."
ssh "$SERVER" bash <<EOF
  set -euo pipefail
  tar -xzf /tmp/wisla-wycena.tar.gz -C $REMOTE_DIR
  cd $REMOTE_DIR
  docker compose down --remove-orphans
  docker compose build --no-cache
  docker compose up -d
  docker compose ps
EOF

echo ">>> Gotowe! Aplikacja dostępna pod https://dynoski.com"
