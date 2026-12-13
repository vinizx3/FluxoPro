#!/usr/bin/env bash
# Daily Postgres backup. Cron example (03:15 every day):
# 15 3 * * * cd /opt/fluxopro && ./backup/backup.sh >> /var/log/fluxopro-backup.log 2>&1
set -euo pipefail
cd "$(dirname "$0")/.."
DEST="${BACKUP_DIR:-/var/backups/fluxopro}"
mkdir -p "$DEST"
FILE="$DEST/fluxopro-$(date +%F-%H%M).sql.gz"
docker compose -f docker-compose.prod.yml exec -T db \
  sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB"' | gzip > "$FILE"
# keep the last 14 days
find "$DEST" -name 'fluxopro-*.sql.gz' -mtime +14 -delete
echo "backup ok: $FILE"