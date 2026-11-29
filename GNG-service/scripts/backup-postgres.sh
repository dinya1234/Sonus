#!/usr/bin/env bash
# Резервная копия PostgreSQL из compose в каталог ./backups.
# Использование: ./scripts/backup-postgres.sh [имя-файла.sql.gz]
set -euo pipefail

cd "$(dirname "$0")/.."
mkdir -p backups

DB="${POSTGRES_DB:-gng}"
FILE="${1:-${DB}-$(date +%Y%m%d-%H%M%S).sql.gz}"
CONTAINER="${POSTGRES_CONTAINER:-gng-postgres}"

docker compose exec -T postgres pg_dump -U "${POSTGRES_USER:-gng}" -d "$DB" | gzip > "backups/$FILE"
echo "Резервная копия сохранена: backups/$FILE"
